package com.example.voucher.port;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherStatus;

/** Storage the services need. The services do not know it is MyBatis. */
public interface VoucherRepository {

    /** Inserts a new voucher (and its lines) or updates the state of an existing one. */
    Voucher save(Voucher voucher);

    Optional<Voucher> findById(long id);

    boolean existsByReceiptKey(String receiptKey);

    List<Voucher> findByStatus(VoucherStatus status);

    Map<VoucherStatus, Long> countByStatus();
}
