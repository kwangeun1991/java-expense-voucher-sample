package com.example.voucher;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import com.example.voucher.domain.Account;
import com.example.voucher.domain.ExpenseRequest;

/** Shared test values. The fixed clock says it is 2026-12-08 10:00 in Seoul. */
public final class TestData {

    public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    public static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-08T01:00:00Z"), ZONE);
    public static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 8, 10, 0);
    public static final LocalDate EXPENSE_DATE = LocalDate.of(2026, 12, 1);

    private TestData() {
    }

    public static ExpenseRequest expense(long supply, long vat, String receiptNo) {
        return new ExpenseRequest("kim", EXPENSE_DATE, "CU 편의점", Account.WELFARE, supply, vat,
                "야근 간식", receiptNo);
    }

    public static ExpenseRequest expense(long supply, long vat) {
        return expense(supply, vat, "R-001");
    }
}
