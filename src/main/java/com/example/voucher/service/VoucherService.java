package com.example.voucher.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.voucher.domain.ErrorCode;
import com.example.voucher.domain.ExpenseRequest;
import com.example.voucher.domain.Role;
import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherException;
import com.example.voucher.port.VoucherRepository;

/** Submit, approve and reject. The rules themselves are in {@link Voucher}. */
@Service
@Transactional
public class VoucherService {

    private final VoucherRepository repository;
    private final Clock clock;

    public VoucherService(VoucherRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public Voucher submit(ExpenseRequest request) {
        Voucher voucher = Voucher.fromExpense(request, LocalDateTime.now(clock));
        if (repository.existsByReceiptKey(voucher.receiptKey())) {
            throw new VoucherException(ErrorCode.DUPLICATE_RECEIPT, "this receipt is already registered");
        }
        return repository.save(voucher);
    }

    @Transactional(readOnly = true)
    public Voucher get(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new VoucherException(ErrorCode.NOT_FOUND, "voucher " + id + " not found"));
    }

    public Voucher approve(long id, String approver, Role role) {
        Voucher voucher = get(id);
        voucher.approve(approver, role);
        return repository.save(voucher);
    }

    public Voucher reject(long id, String approver, Role role, String reason) {
        Voucher voucher = get(id);
        voucher.reject(approver, role, reason);
        return repository.save(voucher);
    }
}
