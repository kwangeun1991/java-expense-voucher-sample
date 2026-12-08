package com.example.voucher;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherStatus;
import com.example.voucher.port.VoucherRepository;

/** A repository kept in memory, so service tests need no database. */
public class InMemoryVoucherRepository implements VoucherRepository {

    private final Map<Long, Voucher> items = new LinkedHashMap<>();
    private long sequence = 0;

    @Override
    public Voucher save(Voucher voucher) {
        if (voucher.id() == null) {
            voucher.assignId(++sequence);
        }
        items.put(voucher.id(), voucher);
        return voucher;
    }

    @Override
    public Optional<Voucher> findById(long id) {
        return Optional.ofNullable(items.get(id));
    }

    @Override
    public boolean existsByReceiptKey(String receiptKey) {
        return items.values().stream().anyMatch(v -> v.receiptKey().equals(receiptKey));
    }

    @Override
    public List<Voucher> findByStatus(VoucherStatus status) {
        return items.values().stream().filter(v -> v.status() == status).toList();
    }

    @Override
    public Map<VoucherStatus, Long> countByStatus() {
        Map<VoucherStatus, Long> counts = new EnumMap<>(VoucherStatus.class);
        for (Voucher voucher : items.values()) {
            counts.merge(voucher.status(), 1L, Long::sum);
        }
        return counts;
    }
}
