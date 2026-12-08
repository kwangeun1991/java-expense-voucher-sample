package com.example.voucher.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.voucher.domain.ExpenseRequest;
import com.example.voucher.domain.Role;
import com.example.voucher.service.DailyReport;
import com.example.voucher.service.ExpenseDraft;
import com.example.voucher.service.MonitoringService;
import com.example.voucher.service.PostingService;
import com.example.voucher.service.ReceiptDraftService;
import com.example.voucher.service.VoucherService;

@RestController
@RequestMapping("/api")
public class VoucherController {

    public record ApprovalRequest(String approver, Role role) {
    }

    public record RejectRequest(String approver, Role role, String reason) {
    }

    private final VoucherService vouchers;
    private final PostingService posting;
    private final ReceiptDraftService drafts;
    private final MonitoringService monitoring;

    public VoucherController(VoucherService vouchers, PostingService posting,
                             ReceiptDraftService drafts, MonitoringService monitoring) {
        this.vouchers = vouchers;
        this.posting = posting;
        this.drafts = drafts;
        this.monitoring = monitoring;
    }

    @PostMapping("/vouchers")
    public ResponseEntity<VoucherResponse> create(@RequestBody ExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(VoucherResponse.from(vouchers.submit(request)));
    }

    @GetMapping("/vouchers/{id}")
    public VoucherResponse get(@PathVariable long id) {
        return VoucherResponse.from(vouchers.get(id));
    }

    @PostMapping("/vouchers/{id}/approve")
    public VoucherResponse approve(@PathVariable long id, @RequestBody ApprovalRequest body) {
        return VoucherResponse.from(vouchers.approve(id, body.approver(), body.role()));
    }

    @PostMapping("/vouchers/{id}/reject")
    public VoucherResponse reject(@PathVariable long id, @RequestBody RejectRequest body) {
        return VoucherResponse.from(vouchers.reject(id, body.approver(), body.role(), body.reason()));
    }

    /** Sends an approved voucher to the ledger. A ledger outage returns 200 with status POST_FAILED. */
    @PostMapping("/vouchers/{id}/post")
    public VoucherResponse post(@PathVariable long id) {
        return VoucherResponse.from(posting.post(id));
    }

    @PostMapping(value = "/receipts/draft", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ExpenseDraft draft(@RequestBody byte[] image) {
        return drafts.draft(image);
    }

    @GetMapping("/monitoring/daily")
    public DailyReport daily() {
        return monitoring.report();
    }
}
