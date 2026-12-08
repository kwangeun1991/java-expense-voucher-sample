package com.example.voucher.port;

import com.example.voucher.domain.Voucher;

/** The accounting system that receives approved vouchers (전기). */
public interface LedgerClient {

    /**
     * Sends the voucher and returns the ledger document number.
     *
     * @throws LedgerUnavailableException when the ledger cannot be reached
     */
    String post(Voucher voucher);
}
