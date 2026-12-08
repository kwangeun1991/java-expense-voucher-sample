package com.example.voucher.service;

import static com.example.voucher.TestData.CLOCK;
import static com.example.voucher.TestData.ZONE;
import static com.example.voucher.TestData.expense;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.example.voucher.InMemoryVoucherRepository;
import com.example.voucher.adapter.FakeLedgerClient;
import com.example.voucher.domain.Role;
import com.example.voucher.domain.Voucher;
import com.example.voucher.domain.VoucherStatus;

class MonitoringServiceTest {

    private static Clock at(String instant) {
        return Clock.fixed(Instant.parse(instant), ZONE);
    }

    private final InMemoryVoucherRepository repository = new InMemoryVoucherRepository();
    private final VoucherService today = new VoucherService(repository, CLOCK);
    private final MonitoringService monitoring = new MonitoringService(repository, CLOCK, 3);

    @Test
    void an_empty_system_shows_zero_for_every_status_and_needs_no_attention() {
        DailyReport report = monitoring.report();

        assertThat(report.date()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(report.counts()).containsOnlyKeys(VoucherStatus.values());
        assertThat(report.counts().values()).containsOnly(0L);
        assertThat(report.needsAttention()).isFalse();
    }

    @Test
    void counts_follow_the_statuses() {
        Voucher first = today.submit(expense(10_000, 1_000, "R-1"));
        today.submit(expense(10_000, 1_000, "R-2"));
        today.approve(first.id(), "park", Role.TEAM_LEAD);

        DailyReport report = monitoring.report();

        assertThat(report.counts().get(VoucherStatus.SUBMITTED)).isEqualTo(1L);
        assertThat(report.counts().get(VoucherStatus.APPROVED)).isEqualTo(1L);
    }

    @Test
    void a_voucher_waiting_longer_than_the_limit_is_reported_as_stale() {
        // Submitted on 12-01, a week before "today".
        VoucherService lastWeek = new VoucherService(repository, at("2026-12-01T01:00:00Z"));
        Voucher old = lastWeek.submit(expense(10_000, 1_000, "R-OLD"));
        Voucher fresh = today.submit(expense(10_000, 1_000, "R-NEW"));

        DailyReport report = monitoring.report();

        assertThat(report.staleSubmittedIds()).containsExactly(old.id());
        assertThat(report.staleSubmittedIds()).doesNotContain(fresh.id());
        assertThat(report.needsAttention()).isTrue();
    }

    @Test
    void a_voucher_exactly_at_the_limit_is_not_stale_yet() {
        // Submitted 12-05 10:00, exactly 3 days before "today" 12-08 10:00.
        VoucherService threeDaysAgo = new VoucherService(repository, at("2026-12-05T01:00:00Z"));
        threeDaysAgo.submit(expense(10_000, 1_000, "R-EDGE"));

        DailyReport report = monitoring.report();

        assertThat(report.staleSubmittedIds()).isEmpty();
        assertThat(report.needsAttention()).isFalse();
    }

    @Test
    void failed_postings_are_listed_and_need_attention() {
        FakeLedgerClient ledger = new FakeLedgerClient(false);
        PostingService posting = new PostingService(repository, ledger);
        Voucher voucher = today.submit(expense(10_000, 1_000));
        today.approve(voucher.id(), "park", Role.TEAM_LEAD);
        posting.post(voucher.id());

        DailyReport report = monitoring.report();

        assertThat(report.postFailedIds()).containsExactly(voucher.id());
        assertThat(report.needsAttention()).isTrue();
    }

    @Test
    void a_shorter_limit_marks_more_vouchers_as_stale() {
        VoucherService yesterday = new VoucherService(repository, at("2026-12-07T01:00:00Z"));
        Voucher voucher = yesterday.submit(expense(10_000, 1_000));
        MonitoringService strict = new MonitoringService(repository, CLOCK, 0);

        assertThat(strict.report().staleSubmittedIds()).containsExactly(voucher.id());
        assertThat(monitoring.report().staleSubmittedIds()).isEmpty();
    }
}
