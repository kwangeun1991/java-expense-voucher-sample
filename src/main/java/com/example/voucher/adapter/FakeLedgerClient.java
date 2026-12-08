package com.example.voucher.adapter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.example.voucher.domain.Voucher;
import com.example.voucher.port.LedgerClient;
import com.example.voucher.port.LedgerUnavailableException;

/** Stand-in for the accounting system. Set ledger.fake.available=false to simulate an outage. */
@Component
public class FakeLedgerClient implements LedgerClient {

    private volatile boolean available;

    public FakeLedgerClient(@Value("${ledger.fake.available:true}") boolean available) {
        this.available = available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    @Override
    public String post(Voucher voucher) {
        if (!available) {
            throw new LedgerUnavailableException("ledger did not respond");
        }
        return "L-" + voucher.id();
    }
}
