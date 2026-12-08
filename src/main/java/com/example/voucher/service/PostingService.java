package com.example.voucher.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.voucher.domain.ErrorCode;
import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherException;
import com.example.voucher.domain.VoucherStatus;
import com.example.voucher.port.LedgerClient;
import com.example.voucher.port.LedgerUnavailableException;
import com.example.voucher.port.VoucherRepository;

/**
 * Sends approved vouchers to the ledger.
 * A ledger outage is not thrown at the caller: the voucher is saved as POST_FAILED
 * with the reason, shows up in the daily report, and can be posted again.
 */
@Service
@Transactional
public class PostingService {

    private final VoucherRepository repository;
    private final LedgerClient ledger;

    public PostingService(VoucherRepository repository, LedgerClient ledger) {
        this.repository = repository;
        this.ledger = ledger;
    }

    public Voucher post(long id) {
        Voucher voucher = repository.findById(id)
                .orElseThrow(() -> new VoucherException(ErrorCode.NOT_FOUND, "voucher " + id + " not found"));

        if (!voucher.status().canMoveTo(VoucherStatus.POSTED)) {
            throw new VoucherException(ErrorCode.ILLEGAL_TRANSITION,
                    "a voucher in status " + voucher.status() + " cannot be posted");
        }

        try {
            ledger.post(voucher);
            voucher.markPosted();
        } catch (LedgerUnavailableException e) {
            voucher.markPostFailed(ErrorCode.LEDGER_UNAVAILABLE + ": " + e.getMessage());
        }
        return repository.save(voucher);
    }
}
