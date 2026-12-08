package com.example.voucher.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.example.voucher.adapter.FakeLedgerClient;
import com.jayway.jsonpath.JsonPath;

/** Calls the real HTTP layer, services, MyBatis mapper and H2 database together. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class VoucherApiTest {

    private static final String CREATE = """
            {"applicant":"kim","expenseDate":"2026-01-15","vendor":"CU 편의점","account":"WELFARE",
             "supplyAmount":10000,"vatAmount":%d,"description":"간식","receiptNo":"%s"}""";

    private static final String APPROVE = "{\"approver\":\"park\",\"role\":\"TEAM_LEAD\"}";

    @Autowired
    MockMvc mvc;

    @Autowired
    FakeLedgerClient ledger;

    private MvcResult create(String receiptNo, int vat) throws Exception {
        return mvc.perform(post("/api/vouchers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE.formatted(vat, receiptNo).getBytes(StandardCharsets.UTF_8)))
                .andReturn();
    }

    private long createdId(String receiptNo) throws Exception {
        MvcResult result = create(receiptNo, 1000);
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void creating_a_voucher_returns_201_with_balanced_lines() throws Exception {
        mvc.perform(post("/api/vouchers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE.formatted(1000, "R-API-1").getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.totalAmount").value(11000))
                .andExpect(jsonPath("$.lines.length()").value(3))
                .andExpect(jsonPath("$.lines[2].side").value("CREDIT"));
    }

    @Test
    void a_voucher_goes_from_submitted_to_approved_to_posted() throws Exception {
        long id = createdId("R-API-2");

        mvc.perform(post("/api/vouchers/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON).content(APPROVE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approver").value("park"));

        mvc.perform(post("/api/vouchers/" + id + "/post"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));

        mvc.perform(get("/api/vouchers/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));

        mvc.perform(get("/api/monitoring/daily"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counts.POSTED").value(1))
                .andExpect(jsonPath("$.needsAttention").value(false));
    }

    @Test
    void a_rejected_voucher_keeps_the_reason() throws Exception {
        long id = createdId("R-API-3");

        mvc.perform(post("/api/vouchers/" + id + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approver\":\"park\",\"role\":\"TEAM_LEAD\",\"reason\":\"no receipt\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("no receipt"));
    }

    @Test
    void a_ledger_outage_returns_post_failed_and_the_retry_succeeds() throws Exception {
        long id = createdId("R-API-4");
        mvc.perform(post("/api/vouchers/" + id + "/approve")
                .contentType(MediaType.APPLICATION_JSON).content(APPROVE));

        ledger.setAvailable(false);
        try {
            mvc.perform(post("/api/vouchers/" + id + "/post"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("POST_FAILED"));

            mvc.perform(get("/api/monitoring/daily"))
                    .andExpect(jsonPath("$.needsAttention").value(true))
                    .andExpect(jsonPath("$.postFailedIds[0]").value(id));
        } finally {
            ledger.setAvailable(true);
        }

        mvc.perform(post("/api/vouchers/" + id + "/post"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
    }

    @Test
    void the_same_receipt_twice_returns_409() throws Exception {
        create("R-API-5", 1000);

        mvc.perform(post("/api/vouchers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE.formatted(1000, "R-API-5").getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RECEIPT"));
    }

    @Test
    void self_approval_returns_403() throws Exception {
        long id = createdId("R-API-6");

        mvc.perform(post("/api/vouchers/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approver\":\"kim\",\"role\":\"TEAM_LEAD\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SELF_APPROVAL"));
    }

    @Test
    void approving_twice_returns_409() throws Exception {
        long id = createdId("R-API-7");
        mvc.perform(post("/api/vouchers/" + id + "/approve")
                .contentType(MediaType.APPLICATION_JSON).content(APPROVE));

        mvc.perform(post("/api/vouchers/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON).content(APPROVE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ILLEGAL_TRANSITION"));
    }

    @Test
    void posting_before_approval_returns_409() throws Exception {
        long id = createdId("R-API-8");

        mvc.perform(post("/api/vouchers/" + id + "/post"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ILLEGAL_TRANSITION"));
    }

    @Test
    void a_wrong_vat_returns_400() throws Exception {
        mvc.perform(post("/api/vouchers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE.formatted(500, "R-API-9").getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_EXPENSE"));
    }

    @Test
    void a_broken_json_body_returns_400() throws Exception {
        mvc.perform(post("/api/vouchers").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void an_unknown_role_returns_400() throws Exception {
        long id = createdId("R-API-10");

        mvc.perform(post("/api/vouchers/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approver\":\"park\",\"role\":\"BOSS\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void an_unknown_voucher_returns_404() throws Exception {
        mvc.perform(get("/api/vouchers/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // ---- receipt OCR draft ----

    @Test
    void a_clear_receipt_draft_needs_no_review() throws Exception {
        mvc.perform(post("/api/receipts/draft")
                        .contentType(MediaType.APPLICATION_OCTET_STREAM)
                        .content("CU 편의점|2026-12-01|11000|1000|0.95".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.needsReview").value(false))
                .andExpect(jsonPath("$.supplyAmount").value(10000))
                .andExpect(jsonPath("$.totalAmount").value(11000));
    }

    @Test
    void a_blurry_receipt_draft_needs_review() throws Exception {
        mvc.perform(post("/api/receipts/draft")
                        .contentType(MediaType.APPLICATION_OCTET_STREAM)
                        .content("CU 편의점|2026-12-01|11000|1000|0.4".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.needsReview").value(true));
    }

    @Test
    void an_ocr_outage_returns_503() throws Exception {
        mvc.perform(post("/api/receipts/draft")
                        .contentType(MediaType.APPLICATION_OCTET_STREAM)
                        .content("OCR_DOWN".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("OCR_UNAVAILABLE"));
    }

    @Test
    void an_empty_receipt_returns_400() throws Exception {
        mvc.perform(post("/api/receipts/draft")
                        .contentType(MediaType.APPLICATION_OCTET_STREAM)
                        .content(new byte[0]))
                .andExpect(status().isBadRequest());
    }
}
