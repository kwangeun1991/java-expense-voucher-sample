package com.example.voucher.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherStatus;
import com.example.voucher.port.VoucherRepository;

/** Daily monitoring: counts per status, vouchers stuck waiting, and failed postings. */
@Service
@Transactional(readOnly = true)
public class MonitoringService {

    private final VoucherRepository repository;
    private final Clock clock;
    private final int staleDays;

    public MonitoringService(VoucherRepository repository, Clock clock,
                             @Value("${voucher.monitoring.stale-days:3}") int staleDays) {
        this.repository = repository;
        this.clock = clock;
        this.staleDays = staleDays;
    }

    public DailyReport report() {
        LocalDateTime now = LocalDateTime.now(clock);

        Map<VoucherStatus, Long> counts = new EnumMap<>(VoucherStatus.class);
        for (VoucherStatus status : VoucherStatus.values()) {
            counts.put(status, 0L);
        }
        counts.putAll(repository.countByStatus());

        LocalDateTime limit = now.minusDays(staleDays);
        List<Long> stale = repository.findByStatus(VoucherStatus.SUBMITTED).stream()
                .filter(voucher -> voucher.submittedAt().isBefore(limit))
                .map(Voucher::id)
                .toList();
        List<Long> failed = repository.findByStatus(VoucherStatus.POST_FAILED).stream()
                .map(Voucher::id)
                .toList();

        return new DailyReport(now.toLocalDate(), counts, stale, failed,
                !stale.isEmpty() || !failed.isEmpty());
    }
}
