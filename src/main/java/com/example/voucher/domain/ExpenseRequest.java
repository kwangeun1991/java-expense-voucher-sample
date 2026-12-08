package com.example.voucher.domain;

import java.time.LocalDate;

/** What an employee enters: one receipt, split into supply amount and VAT. */
public record ExpenseRequest(
        String applicant,
        LocalDate expenseDate,
        String vendor,
        Account account,
        long supplyAmount,
        long vatAmount,
        String description,
        String receiptNo) {
}
