package com.example.voucher.adapter.mybatis;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import com.example.voucher.domain.Account;
import com.example.voucher.domain.ErrorCode;
import com.example.voucher.domain.Side;
import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherException;
import com.example.voucher.domain.VoucherLine;
import com.example.voucher.domain.VoucherStatus;
import com.example.voucher.port.VoucherRepository;

@Repository
public class MyBatisVoucherRepository implements VoucherRepository {

    private final VoucherMapper mapper;

    public MyBatisVoucherRepository(VoucherMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Voucher save(Voucher voucher) {
        try {
            if (voucher.id() == null) {
                VoucherRow row = toRow(voucher);
                mapper.insertVoucher(row);
                voucher.assignId(row.id);

                int lineNo = 0;
                for (VoucherLine line : voucher.lines()) {
                    mapper.insertLine(toLineRow(row.id, lineNo++, line));
                }
            } else {
                mapper.updateState(toRow(voucher));
            }
        } catch (DataIntegrityViolationException e) {
            // The only unique rule is the receipt key, so this means a duplicate receipt.
            throw new VoucherException(ErrorCode.DUPLICATE_RECEIPT, "this receipt is already registered");
        }
        return voucher;
    }

    @Override
    public Optional<Voucher> findById(long id) {
        VoucherRow row = mapper.selectById(id);
        return row == null ? Optional.empty() : Optional.of(toDomain(row));
    }

    @Override
    public boolean existsByReceiptKey(String receiptKey) {
        return mapper.countByReceiptKey(receiptKey) > 0;
    }

    @Override
    public List<Voucher> findByStatus(VoucherStatus status) {
        return mapper.selectByStatus(status.name()).stream().map(this::toDomain).toList();
    }

    @Override
    public Map<VoucherStatus, Long> countByStatus() {
        Map<VoucherStatus, Long> counts = new EnumMap<>(VoucherStatus.class);
        for (StatusCount count : mapper.countByStatus()) {
            counts.put(VoucherStatus.valueOf(count.status), count.cnt);
        }
        return counts;
    }

    // ---- mapping between rows and the domain object ----

    private static VoucherRow toRow(Voucher voucher) {
        VoucherRow row = new VoucherRow();
        row.id = voucher.id();
        row.applicant = voucher.applicant();
        row.expenseDate = voucher.expenseDate();
        row.vendor = voucher.vendor();
        row.description = voucher.description();
        row.receiptKey = voucher.receiptKey();
        row.status = voucher.status().name();
        row.approver = voucher.approver();
        row.rejectReason = voucher.rejectReason();
        row.postingError = voucher.postingError();
        row.submittedAt = voucher.submittedAt();
        return row;
    }

    private static LineRow toLineRow(long voucherId, int lineNo, VoucherLine line) {
        LineRow row = new LineRow();
        row.voucherId = voucherId;
        row.lineNo = lineNo;
        row.account = line.account().name();
        row.side = line.side().name();
        row.amount = line.amount();
        return row;
    }

    private Voucher toDomain(VoucherRow row) {
        List<VoucherLine> lines = mapper.selectLines(row.id).stream()
                .map(line -> new VoucherLine(Account.valueOf(line.account), Side.valueOf(line.side), line.amount))
                .toList();
        return Voucher.restore(row.id, row.applicant, row.expenseDate, row.vendor, row.description,
                row.receiptKey, lines, VoucherStatus.valueOf(row.status), row.approver, row.rejectReason,
                row.postingError, row.submittedAt);
    }
}
