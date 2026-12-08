package com.example.voucher.web;

import java.time.LocalDate;
import java.util.List;

import com.example.voucher.domain.Voucher;

public record VoucherResponse(
        Long id,
        String status,
        String applicant,
        LocalDate expenseDate,
        String vendor,
        long totalAmount,
        List<LineResponse> lines,
        String approver,
        String rejectReason,
        String postingError) {

    public record LineResponse(String accountCode, String accountName, String side, long amount) {
    }

    public static VoucherResponse from(Voucher voucher) {
        List<LineResponse> lines = voucher.lines().stream()
                .map(line -> new LineResponse(line.account().code(), line.account().label(),
                        line.side().name(), line.amount()))
                .toList();
        return new VoucherResponse(voucher.id(), voucher.status().name(), voucher.applicant(),
                voucher.expenseDate(), voucher.vendor(), voucher.totalAmount(), lines,
                voucher.approver(), voucher.rejectReason(), voucher.postingError());
    }
}
