package com.example.voucher.service;

import static com.example.voucher.TestData.CLOCK;
import static com.example.voucher.TestData.EXPENSE_DATE;
import static com.example.voucher.TestData.expense;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.example.voucher.InMemoryVoucherRepository;
import com.example.voucher.domain.Account;
import com.example.voucher.domain.ErrorCode;
import com.example.voucher.domain.ExpenseRequest;
import com.example.voucher.domain.Role;
import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherException;
import com.example.voucher.domain.VoucherStatus;

class VoucherServiceTest {

    private final InMemoryVoucherRepository repository = new InMemoryVoucherRepository();
    private final VoucherService service = new VoucherService(repository, CLOCK);

    private static void assertCode(ErrorCode expected, Runnable action) {
        VoucherException error = assertThrows(VoucherException.class, action::run);
        assertThat(error.code()).isEqualTo(expected);
    }

    @Test
    void submit_saves_the_voucher_and_gives_it_an_id() {
        Voucher voucher = service.submit(expense(10_000, 1_000));

        assertThat(voucher.id()).isNotNull();
        assertThat(voucher.status()).isEqualTo(VoucherStatus.SUBMITTED);
        assertThat(service.get(voucher.id()).totalAmount()).isEqualTo(11_000);
    }

    @Test
    void submit_stamps_the_time_from_the_clock() {
        Voucher voucher = service.submit(expense(10_000, 1_000));

        assertThat(voucher.submittedAt()).hasToString("2026-12-08T10:00");
    }

    @Test
    void the_same_receipt_cannot_be_submitted_twice() {
        service.submit(expense(10_000, 1_000, "R-1"));

        assertCode(ErrorCode.DUPLICATE_RECEIPT, () -> service.submit(expense(10_000, 1_000, "R-1")));
    }

    @Test
    void a_duplicate_is_found_even_when_spaces_and_case_differ() {
        service.submit(expense(10_000, 1_000, "R-1"));
        ExpenseRequest sameReceipt = new ExpenseRequest("kim", EXPENSE_DATE, " cu  편의점 ",
                Account.WELFARE, 10_000, 1_000, "", "r-1");

        assertCode(ErrorCode.DUPLICATE_RECEIPT, () -> service.submit(sameReceipt));
    }

    @Test
    void a_different_receipt_number_is_accepted() {
        service.submit(expense(10_000, 1_000, "R-1"));

        assertThat(service.submit(expense(10_000, 1_000, "R-2")).id()).isNotNull();
    }

    @Test
    void an_invalid_expense_is_not_saved() {
        assertCode(ErrorCode.INVALID_EXPENSE, () -> service.submit(expense(10_000, 500)));

        assertThat(repository.countByStatus()).isEmpty();
    }

    @Test
    void get_reports_an_unknown_id() {
        assertCode(ErrorCode.NOT_FOUND, () -> service.get(999));
    }

    @Test
    void approve_is_saved() {
        Voucher voucher = service.submit(expense(10_000, 1_000));

        service.approve(voucher.id(), "park", Role.TEAM_LEAD);

        Voucher saved = service.get(voucher.id());
        assertThat(saved.status()).isEqualTo(VoucherStatus.APPROVED);
        assertThat(saved.approver()).isEqualTo("park");
    }

    @Test
    void reject_is_saved_with_its_reason() {
        Voucher voucher = service.submit(expense(10_000, 1_000));

        service.reject(voucher.id(), "park", Role.TEAM_LEAD, "no receipt");

        Voucher saved = service.get(voucher.id());
        assertThat(saved.status()).isEqualTo(VoucherStatus.REJECTED);
        assertThat(saved.rejectReason()).isEqualTo("no receipt");
    }

    @Test
    void approving_an_unknown_voucher_fails() {
        assertCode(ErrorCode.NOT_FOUND, () -> service.approve(999, "park", Role.TEAM_LEAD));
    }

    @Test
    void a_failed_approval_leaves_the_voucher_unchanged() {
        Voucher voucher = service.submit(expense(10_000, 1_000));

        assertCode(ErrorCode.SELF_APPROVAL, () -> service.approve(voucher.id(), "kim", Role.TEAM_LEAD));

        assertThat(service.get(voucher.id()).status()).isEqualTo(VoucherStatus.SUBMITTED);
    }
}
