package com.example.voucher.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.example.voucher.adapter.FakeOcrClient;
import com.example.voucher.domain.ErrorCode;
import com.example.voucher.domain.VoucherException;
import com.example.voucher.port.OcrResult;

class ReceiptDraftServiceTest {

    private final ReceiptDraftService service = new ReceiptDraftService(new FakeOcrClient());

    private static byte[] image(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static ErrorCode codeOf(Runnable action) {
        return assertThrows(VoucherException.class, action::run).code();
    }

    @Test
    void a_clear_receipt_needs_no_review() {
        ExpenseDraft draft = service.draft(image("CU 편의점|2026-12-01|11000|1000|0.95"));

        assertThat(draft.needsReview()).isFalse();
        assertThat(draft.reasons()).isEmpty();
        assertThat(draft.vendor()).isEqualTo("CU 편의점");
        assertThat(draft.expenseDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(draft.supplyAmount()).isEqualTo(10_000L);
        assertThat(draft.vatAmount()).isEqualTo(1_000L);
        assertThat(draft.totalAmount()).isEqualTo(11_000L);
    }

    @Test
    void a_receipt_without_vat_is_accepted_when_the_vat_is_zero() {
        ExpenseDraft draft = service.draft(image("서점|2026-12-01|10000|0|0.9"));

        assertThat(draft.needsReview()).isFalse();
        assertThat(draft.supplyAmount()).isEqualTo(10_000L);
    }

    @Test
    void low_confidence_needs_review() {
        ExpenseDraft draft = service.draft(image("CU 편의점|2026-12-01|11000|1000|0.5"));

        assertThat(draft.needsReview()).isTrue();
        assertThat(draft.reasons()).contains("OCR confidence is low");
    }

    @Test
    void confidence_exactly_at_the_limit_is_accepted() {
        ExpenseDraft draft = service.draft(image("CU 편의점|2026-12-01|11000|1000|0.8"));

        assertThat(draft.needsReview()).isFalse();
    }

    @Test
    void a_missing_vat_needs_review() {
        ExpenseDraft draft = service.draft(image("CU 편의점|2026-12-01|11000||0.95"));

        assertThat(draft.needsReview()).isTrue();
        assertThat(draft.reasons()).contains("VAT is missing");
        assertThat(draft.supplyAmount()).isNull();
    }

    @Test
    void a_vat_that_does_not_fit_needs_review() {
        ExpenseDraft draft = service.draft(image("CU 편의점|2026-12-01|11000|5000|0.95"));

        assertThat(draft.needsReview()).isTrue();
        assertThat(draft.reasons()).contains("VAT does not match the supply amount");
    }

    @Test
    void an_unreadable_receipt_lists_every_missing_field() {
        ExpenseDraft draft = service.draft(image("garbage"));

        assertThat(draft.needsReview()).isTrue();
        assertThat(draft.reasons()).contains("vendor is missing", "date is missing",
                "total amount is missing", "OCR confidence is low");
    }

    @Test
    void a_custom_ocr_result_is_used_as_is() {
        ReceiptDraftService custom = new ReceiptDraftService(
                bytes -> new OcrResult("GS25", LocalDate.of(2026, 12, 2), 5_500L, 500L, 0.99));

        ExpenseDraft draft = custom.draft(image("x"));

        assertThat(draft.needsReview()).isFalse();
        assertThat(draft.supplyAmount()).isEqualTo(5_000L);
    }

    @Test
    void an_empty_image_is_rejected() {
        assertThat(codeOf(() -> service.draft(new byte[0]))).isEqualTo(ErrorCode.INVALID_REQUEST);
        assertThat(codeOf(() -> service.draft(null))).isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    void an_ocr_outage_is_reported_as_unavailable() {
        assertThat(codeOf(() -> service.draft(image("OCR_DOWN")))).isEqualTo(ErrorCode.OCR_UNAVAILABLE);
    }
}
