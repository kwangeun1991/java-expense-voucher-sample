package com.example.voucher.service;

import java.time.LocalDate;
import java.util.List;

/**
 * A suggestion made from a receipt image. It is never saved as a voucher by itself:
 * the employee checks it, then submits it as an expense.
 */
public record ExpenseDraft(
        String vendor,
        LocalDate expenseDate,
        Long supplyAmount,
        Long vatAmount,
        Long totalAmount,
        boolean needsReview,
        List<String> reasons) {
}
