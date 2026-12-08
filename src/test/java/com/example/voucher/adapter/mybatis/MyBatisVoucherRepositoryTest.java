package com.example.voucher.adapter.mybatis;

import static com.example.voucher.TestData.NOW;
import static com.example.voucher.TestData.expense;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.example.voucher.domain.Account;
import com.example.voucher.domain.ErrorCode;
import com.example.voucher.domain.Role;
import com.example.voucher.domain.Side;
import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherException;
import com.example.voucher.domain.VoucherLine;
import com.example.voucher.domain.VoucherStatus;
import com.example.voucher.port.VoucherRepository;

/** Runs the real MyBatis mapper against an in-memory H2 database. Each test is rolled back. */
@SpringBootTest
@Transactional
class MyBatisVoucherRepositoryTest {

    @Autowired
    VoucherRepository repository;

    private Voucher newVoucher(String receiptNo) {
        return Voucher.fromExpense(expense(10_000, 1_000, receiptNo), NOW);
    }

    @Test
    void a_saved_voucher_can_be_read_back_with_its_lines_in_order() {
        Voucher saved = repository.save(newVoucher("R-1"));

        Voucher loaded = repository.findById(saved.id()).orElseThrow();

        assertThat(loaded.id()).isEqualTo(saved.id());
        assertThat(loaded.applicant()).isEqualTo("kim");
        assertThat(loaded.vendor()).isEqualTo("CU 편의점");
        assertThat(loaded.description()).isEqualTo("야근 간식");
        assertThat(loaded.expenseDate()).isEqualTo(saved.expenseDate());
        assertThat(loaded.submittedAt()).isEqualTo(NOW);
        assertThat(loaded.status()).isEqualTo(VoucherStatus.SUBMITTED);
        assertThat(loaded.receiptKey()).isEqualTo(saved.receiptKey());
        assertThat(loaded.lines()).containsExactly(
                new VoucherLine(Account.WELFARE, Side.DEBIT, 10_000),
                new VoucherLine(Account.VAT_INPUT, Side.DEBIT, 1_000),
                new VoucherLine(Account.PAYABLE, Side.CREDIT, 11_000));
        assertThat(loaded.approver()).isNull();
        assertThat(loaded.rejectReason()).isNull();
        assertThat(loaded.postingError()).isNull();
    }

    @Test
    void each_new_voucher_gets_its_own_id() {
        Voucher first = repository.save(newVoucher("R-1"));
        Voucher second = repository.save(newVoucher("R-2"));

        assertThat(first.id()).isNotEqualTo(second.id());
    }

    @Test
    void a_missing_voucher_is_empty() {
        assertThat(repository.findById(987_654)).isEmpty();
    }

    @Test
    void a_status_change_is_stored() {
        Voucher voucher = repository.save(newVoucher("R-1"));
        voucher.approve("park", Role.TEAM_LEAD);
        repository.save(voucher);

        Voucher loaded = repository.findById(voucher.id()).orElseThrow();

        assertThat(loaded.status()).isEqualTo(VoucherStatus.APPROVED);
        assertThat(loaded.approver()).isEqualTo("park");
    }

    @Test
    void a_reject_reason_and_a_posting_error_are_stored() {
        Voucher rejected = repository.save(newVoucher("R-1"));
        rejected.reject("park", Role.TEAM_LEAD, "no receipt");
        repository.save(rejected);

        Voucher failed = repository.save(newVoucher("R-2"));
        failed.approve("park", Role.TEAM_LEAD);
        failed.markPostFailed("LEDGER_UNAVAILABLE: ledger did not respond");
        repository.save(failed);

        assertThat(repository.findById(rejected.id()).orElseThrow().rejectReason()).isEqualTo("no receipt");
        assertThat(repository.findById(failed.id()).orElseThrow().postingError())
                .isEqualTo("LEDGER_UNAVAILABLE: ledger did not respond");
    }

    @Test
    void an_error_cleared_by_a_successful_retry_is_stored_as_empty() {
        Voucher voucher = repository.save(newVoucher("R-1"));
        voucher.approve("park", Role.TEAM_LEAD);
        voucher.markPostFailed("down");
        repository.save(voucher);

        voucher.markPosted();
        repository.save(voucher);

        Voucher loaded = repository.findById(voucher.id()).orElseThrow();
        assertThat(loaded.status()).isEqualTo(VoucherStatus.POSTED);
        assertThat(loaded.postingError()).isNull();
    }

    @Test
    void the_database_refuses_the_same_receipt_twice() {
        repository.save(newVoucher("R-1"));

        VoucherException error = assertThrows(VoucherException.class,
                () -> repository.save(newVoucher("R-1")));

        assertThat(error.code()).isEqualTo(ErrorCode.DUPLICATE_RECEIPT);
    }

    @Test
    void existsByReceiptKey_finds_a_saved_receipt() {
        Voucher voucher = repository.save(newVoucher("R-1"));

        assertThat(repository.existsByReceiptKey(voucher.receiptKey())).isTrue();
        assertThat(repository.existsByReceiptKey("nope")).isFalse();
    }

    @Test
    void vouchers_can_be_listed_and_counted_by_status() {
        Voucher first = repository.save(newVoucher("R-1"));
        repository.save(newVoucher("R-2"));
        first.approve("park", Role.TEAM_LEAD);
        repository.save(first);

        assertThat(repository.findByStatus(VoucherStatus.SUBMITTED)).hasSize(1);
        assertThat(repository.findByStatus(VoucherStatus.APPROVED)).hasSize(1);
        assertThat(repository.findByStatus(VoucherStatus.POSTED)).isEmpty();
        assertThat(repository.countByStatus())
                .containsEntry(VoucherStatus.SUBMITTED, 1L)
                .containsEntry(VoucherStatus.APPROVED, 1L)
                .doesNotContainKey(VoucherStatus.POSTED);
    }
}
