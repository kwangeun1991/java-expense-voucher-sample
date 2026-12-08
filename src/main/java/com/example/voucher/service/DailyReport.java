package com.example.voucher.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.example.voucher.domain.VoucherStatus;

/** What an operator looks at every morning. */
public record DailyReport(
        LocalDate date,
        Map<VoucherStatus, Long> counts,
        List<Long> staleSubmittedIds,
        List<Long> postFailedIds,
        boolean needsAttention) {
}
