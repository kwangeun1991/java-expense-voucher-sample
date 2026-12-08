package com.example.voucher.service;

import static com.example.voucher.TestData.CLOCK;
import static com.example.voucher.TestData.expense;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.example.voucher.InMemoryVoucherRepository;
import com.example.voucher.adapter.FakeLedgerClient;
import com.example.voucher.domain.ErrorCode;
import com.example.voucher.domain.Role;
import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherException;
import com.example.voucher.domain.VoucherStatus;

class PostingServiceTest {

    private final InMemoryVoucherRepository repository = new InMemoryVoucherRepository();
    private final VoucherService vouchers = new VoucherService(repository, CLOCK);
    private final FakeLedgerClient ledger = new FakeLedgerClient(true);
    private final PostingService posting = new PostingService(repository, ledger);

    private long approvedVoucher() {
        Voucher voucher = vouchers.submit(expense(10_000, 1_000));
        vouchers.approve(voucher.id(), "park", Role.TEAM_LEAD);
        return voucher.id();
    }

    private static void assertCode(ErrorCode expected, Runnable action) {
        VoucherException error = assertThrows(VoucherException.class, action::run);
        assertThat(error.code()).isEqualTo(expected);
    }

    @Test
    void an_approved_voucher_is_posted() {
        long id = approvedVoucher();

        Voucher result = posting.post(id);

        assertThat(result.status()).isEqualTo(VoucherStatus.POSTED);
        assertThat(vouchers.get(id).status()).isEqualTo(VoucherStatus.POSTED);
    }

    @Test
    void a_ledger_outage_is_saved_as_post_failed_and_not_thrown() {
        long id = approvedVoucher();
        ledger.setAvailable(false);

        Voucher result = posting.post(id);

        assertThat(result.status()).isEqualTo(VoucherStatus.POST_FAILED);
        assertThat(result.postingError()).contains("LEDGER_UNAVAILABLE");
        assertThat(vouchers.get(id).status()).isEqualTo(VoucherStatus.POST_FAILED);
    }

    @Test
    void a_failed_posting_can_be_retried_after_the_ledger_is_back() {
        long id = approvedVoucher();
        ledger.setAvailable(false);
        posting.post(id);

        ledger.setAvailable(true);
        Voucher retried = posting.post(id);

        assertThat(retried.status()).isEqualTo(VoucherStatus.POSTED);
        assertThat(retried.postingError()).isNull();
    }

    @Test
    void a_retry_can_fail_again() {
        long id = approvedVoucher();
        ledger.setAvailable(false);
        posting.post(id);

        Voucher again = posting.post(id);

        assertThat(again.status()).isEqualTo(VoucherStatus.POST_FAILED);
    }

    @Test
    void a_submitted_voucher_cannot_be_posted() {
        Voucher voucher = vouchers.submit(expense(10_000, 1_000));

        assertCode(ErrorCode.ILLEGAL_TRANSITION, () -> posting.post(voucher.id()));
    }

    @Test
    void a_posted_voucher_cannot_be_posted_again() {
        long id = approvedVoucher();
        posting.post(id);

        assertCode(ErrorCode.ILLEGAL_TRANSITION, () -> posting.post(id));
    }

    @Test
    void a_rejected_voucher_cannot_be_posted() {
        Voucher voucher = vouchers.submit(expense(10_000, 1_000));
        vouchers.reject(voucher.id(), "park", Role.TEAM_LEAD, "no receipt");

        assertCode(ErrorCode.ILLEGAL_TRANSITION, () -> posting.post(voucher.id()));
    }

    @Test
    void posting_an_unknown_voucher_fails() {
        assertCode(ErrorCode.NOT_FOUND, () -> posting.post(999));
    }
}
