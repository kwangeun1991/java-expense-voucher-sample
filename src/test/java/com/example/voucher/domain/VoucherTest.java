package com.example.voucher.domain;

import static com.example.voucher.TestData.EXPENSE_DATE;
import static com.example.voucher.TestData.NOW;
import static com.example.voucher.TestData.expense;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class VoucherTest {

    private static void assertCode(ErrorCode expected, Executable action) {
        VoucherException error = assertThrows(VoucherException.class, action);
        assertThat(error.code()).isEqualTo(expected);
    }

    private static Voucher voucher(long supply, long vat) {
        return Voucher.fromExpense(expense(supply, vat), NOW);
    }

    // ---- creating a voucher ----

    @Test
    void creates_a_balanced_voucher_with_vat() {
        Voucher voucher = voucher(10_000, 1_000);

        assertThat(voucher.lines()).containsExactly(
                new VoucherLine(Account.WELFARE, Side.DEBIT, 10_000),
                new VoucherLine(Account.VAT_INPUT, Side.DEBIT, 1_000),
                new VoucherLine(Account.PAYABLE, Side.CREDIT, 11_000));
        assertThat(voucher.totalAmount()).isEqualTo(11_000);
        assertThat(voucher.status()).isEqualTo(VoucherStatus.SUBMITTED);
        assertThat(voucher.submittedAt()).isEqualTo(NOW);
    }

    @Test
    void a_voucher_without_vat_has_two_lines() {
        Voucher voucher = voucher(10_000, 0);

        assertThat(voucher.lines()).containsExactly(
                new VoucherLine(Account.WELFARE, Side.DEBIT, 10_000),
                new VoucherLine(Account.PAYABLE, Side.CREDIT, 10_000));
    }

    @Test
    void vat_may_differ_from_ten_percent_by_one_won() {
        assertThat(voucher(10_000, 1_001).totalAmount()).isEqualTo(11_001);
        assertCode(ErrorCode.INVALID_EXPENSE, () -> voucher(10_000, 1_002));
    }

    @Test
    void vat_that_does_not_fit_the_supply_amount_is_rejected() {
        assertCode(ErrorCode.INVALID_EXPENSE, () -> voucher(10_000, 500));
    }

    @Test
    void invalid_input_is_rejected() {
        List<ExpenseRequest> bad = List.of(
                new ExpenseRequest(" ", EXPENSE_DATE, "CU", Account.WELFARE, 10_000, 1_000, "", "R-1"),
                new ExpenseRequest("kim", EXPENSE_DATE, null, Account.WELFARE, 10_000, 1_000, "", "R-1"),
                new ExpenseRequest("kim", EXPENSE_DATE, "CU", Account.WELFARE, 10_000, 1_000, "", " "),
                new ExpenseRequest("kim", null, "CU", Account.WELFARE, 10_000, 1_000, "", "R-1"),
                new ExpenseRequest("kim", LocalDate.of(2026, 12, 9), "CU", Account.WELFARE, 10_000, 1_000, "", "R-1"),
                new ExpenseRequest("kim", EXPENSE_DATE, "CU", null, 10_000, 1_000, "", "R-1"),
                new ExpenseRequest("kim", EXPENSE_DATE, "CU", Account.PAYABLE, 10_000, 1_000, "", "R-1"),
                new ExpenseRequest("kim", EXPENSE_DATE, "CU", Account.WELFARE, 0, 0, "", "R-1"),
                new ExpenseRequest("kim", EXPENSE_DATE, "CU", Account.WELFARE, 10_000, -1, "", "R-1"));

        for (ExpenseRequest request : bad) {
            assertCode(ErrorCode.INVALID_EXPENSE, () -> Voucher.fromExpense(request, NOW));
        }
    }

    @Test
    void a_null_expense_is_rejected() {
        assertCode(ErrorCode.INVALID_EXPENSE, () -> Voucher.fromExpense(null, NOW));
    }

    @Test
    void the_same_receipt_gets_the_same_key_even_if_spaces_and_case_differ() {
        String first = Voucher.receiptKey("CU  편의점", EXPENSE_DATE, 11_000, " R-001 ");
        String second = Voucher.receiptKey(" cu 편의점", EXPENSE_DATE, 11_000, "r-001");

        assertThat(first).isEqualTo(second);
    }

    @Test
    void different_receipts_get_different_keys() {
        String first = Voucher.receiptKey("CU 편의점", EXPENSE_DATE, 11_000, "R-001");

        assertThat(first).isNotEqualTo(Voucher.receiptKey("CU 편의점", EXPENSE_DATE, 12_000, "R-001"));
        assertThat(first).isNotEqualTo(Voucher.receiptKey("CU 편의점", EXPENSE_DATE, 11_000, "R-002"));
        assertThat(first).isNotEqualTo(Voucher.receiptKey("GS25", EXPENSE_DATE, 11_000, "R-001"));
    }

    // ---- approval ----

    @Test
    void a_team_lead_can_approve_within_the_limit() {
        Voucher voucher = voucher(10_000, 1_000);

        voucher.approve("park", Role.TEAM_LEAD);

        assertThat(voucher.status()).isEqualTo(VoucherStatus.APPROVED);
        assertThat(voucher.approver()).isEqualTo("park");
    }

    @Test
    void a_team_lead_can_approve_exactly_the_limit() {
        Voucher voucher = voucher(909_091, 90_909);

        assertThat(voucher.totalAmount()).isEqualTo(1_000_000);
        voucher.approve("park", Role.TEAM_LEAD);

        assertThat(voucher.status()).isEqualTo(VoucherStatus.APPROVED);
    }

    @Test
    void a_team_lead_cannot_approve_above_the_limit_but_finance_can() {
        Voucher voucher = voucher(1_000_000, 100_000);

        assertCode(ErrorCode.APPROVAL_LIMIT, () -> voucher.approve("park", Role.TEAM_LEAD));
        assertThat(voucher.status()).isEqualTo(VoucherStatus.SUBMITTED);

        voucher.approve("han", Role.FINANCE_MANAGER);
        assertThat(voucher.status()).isEqualTo(VoucherStatus.APPROVED);
    }

    @Test
    void an_employee_cannot_approve() {
        assertCode(ErrorCode.APPROVAL_LIMIT, () -> voucher(10_000, 1_000).approve("lee", Role.EMPLOYEE));
    }

    @Test
    void applicants_cannot_approve_their_own_voucher() {
        Voucher voucher = voucher(10_000, 1_000);

        assertCode(ErrorCode.SELF_APPROVAL, () -> voucher.approve("KIM", Role.FINANCE_MANAGER));
    }

    @Test
    void approver_and_role_are_required() {
        Voucher voucher = voucher(10_000, 1_000);

        assertCode(ErrorCode.INVALID_REQUEST, () -> voucher.approve(" ", Role.TEAM_LEAD));
        assertCode(ErrorCode.INVALID_REQUEST, () -> voucher.approve("park", null));
    }

    @Test
    void rejecting_needs_a_reason_and_stores_it() {
        Voucher voucher = voucher(10_000, 1_000);

        assertCode(ErrorCode.INVALID_REQUEST, () -> voucher.reject("park", Role.TEAM_LEAD, " "));

        voucher.reject("park", Role.TEAM_LEAD, " 영수증이 흐립니다 ");
        assertThat(voucher.status()).isEqualTo(VoucherStatus.REJECTED);
        assertThat(voucher.rejectReason()).isEqualTo("영수증이 흐립니다");
    }

    // ---- status path ----

    @Test
    void a_voucher_cannot_be_approved_twice_or_rejected_after_approval() {
        Voucher voucher = voucher(10_000, 1_000);
        voucher.approve("park", Role.TEAM_LEAD);

        assertCode(ErrorCode.ILLEGAL_TRANSITION, () -> voucher.approve("park", Role.TEAM_LEAD));
        assertCode(ErrorCode.ILLEGAL_TRANSITION, () -> voucher.reject("park", Role.TEAM_LEAD, "late"));
    }

    @Test
    void a_rejected_voucher_cannot_be_approved() {
        Voucher voucher = voucher(10_000, 1_000);
        voucher.reject("park", Role.TEAM_LEAD, "no receipt");

        assertCode(ErrorCode.ILLEGAL_TRANSITION, () -> voucher.approve("park", Role.TEAM_LEAD));
    }

    @Test
    void posting_can_fail_and_then_succeed_on_retry() {
        Voucher voucher = voucher(10_000, 1_000);
        voucher.approve("park", Role.TEAM_LEAD);

        voucher.markPostFailed("ledger down");
        assertThat(voucher.status()).isEqualTo(VoucherStatus.POST_FAILED);
        assertThat(voucher.postingError()).isEqualTo("ledger down");

        voucher.markPosted();
        assertThat(voucher.status()).isEqualTo(VoucherStatus.POSTED);
        assertThat(voucher.postingError()).isNull();
    }

    @Test
    void a_voucher_cannot_be_posted_before_approval_or_changed_after_posting() {
        Voucher voucher = voucher(10_000, 1_000);

        assertCode(ErrorCode.ILLEGAL_TRANSITION, voucher::markPosted);

        voucher.approve("park", Role.TEAM_LEAD);
        voucher.markPosted();
        assertCode(ErrorCode.ILLEGAL_TRANSITION, () -> voucher.markPostFailed("x"));
    }

    @Test
    void the_id_can_be_assigned_only_once() {
        Voucher voucher = voucher(10_000, 1_000);
        voucher.assignId(7);

        assertThat(voucher.id()).isEqualTo(7L);
        assertThrows(IllegalStateException.class, () -> voucher.assignId(8));
    }
}
