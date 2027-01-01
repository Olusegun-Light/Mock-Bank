package com.olusegunlight.mockbank.transferview.service;

import com.olusegunlight.mockbank.TestcontainersConfiguration;
import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.settlement.domain.SettlementAccount;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import com.olusegunlight.mockbank.settlement.repository.EventStore;
import com.olusegunlight.mockbank.transferview.dto.ProjectionStatus;
import com.olusegunlight.mockbank.transferview.dto.TransferView;
import com.olusegunlight.mockbank.transferview.repository.TransferViewRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class TransferViewProjectionTest {

    private static final AtomicLong SESSIONS = new AtomicLong(System.currentTimeMillis() * 1_000 + 500_000_000);

    @Autowired
    private TransferViewProjection projection;

    @Autowired
    private TransferViewRepository transfers;

    @Autowired
    private EventStore events;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void aTimedOutTransferThatWentThroughIsListedAsReportedDifferently() {
        TransferRecorded recorded = record(NipResponseCode.TIMEOUT, NipResponseCode.APPROVED);

        projection.catchUp();

        assertThat(transfers.search("97", true, false, 200))
                .filteredOn(view -> view.sessionId().equals(recorded.sessionId()))
                .singleElement()
                .satisfies(view -> {
                    assertThat(view.amountMinor()).isEqualTo(7_700);
                    assertThat(view.actualCode()).isEqualTo("00");
                    assertThat(view.reportedDifferently()).isTrue();
                });
    }

    @Test
    void aTransferReportedTruthfullyIsLeftOutOfTheReportedDifferentlyList() {
        TransferRecorded recorded = record(NipResponseCode.APPROVED, NipResponseCode.APPROVED);

        projection.catchUp();

        assertThat(transfers.search(null, false, false, 200)).extracting(TransferView::sessionId)
                .contains(recorded.sessionId());
        assertThat(transfers.search(null, true, false, 200)).extracting(TransferView::sessionId)
                .doesNotContain(recorded.sessionId());
    }

    @Test
    void afterCatchingUpTheViewHoldsEveryRecordedTransferExactlyOnce() {
        record(NipResponseCode.APPROVED, NipResponseCode.APPROVED);
        record(NipResponseCode.IN_PROGRESS, NipResponseCode.INSUFFICIENT_FUNDS);

        projection.catchUp();
        int secondRun = projection.catchUp();

        long recordedTransfers = jdbc.sql(
                        "SELECT count(*) FROM settlement_events WHERE event_type = 'TRANSFER_RECORDED'")
                .query(Long.class).single();
        long viewRows = jdbc.sql("SELECT count(*) FROM transfer_view").query(Long.class).single();
        long checkpoint = jdbc.sql("SELECT last_version FROM projection_checkpoints WHERE name = 'transfer-view'")
                .query(Long.class).single();
        assertThat(secondRun).isZero();
        assertThat(viewRows).isEqualTo(recordedTransfers);
        assertThat(checkpoint).isEqualTo(SettlementAccount.replay(events.loadAll()).version());
    }

    @Test
    void theStatusShowsHowFarBehindTheViewIs() {
        projection.catchUp();
        record(NipResponseCode.APPROVED, NipResponseCode.APPROVED);
        record(NipResponseCode.APPROVED, NipResponseCode.APPROVED);

        ProjectionStatus status = projection.status();

        assertThat(status.lag()).isBetween(0L, 2L);
        assertThat(status.latestVersion() - status.checkpoint()).isEqualTo(status.lag());
        projection.catchUp();
        assertThat(projection.status().lag()).isZero();
    }

    @Test
    void aRebuildRecreatesTheSameViewFromTheEvents() {
        record(NipResponseCode.TIMEOUT, NipResponseCode.APPROVED);
        projection.catchUp();
        List<TransferView> before = transfers.search(null, false, false, 200);
        jdbc.sql("DELETE FROM transfer_view").update();

        ProjectionStatus status = projection.rebuild();

        assertThat(status.lag()).isZero();
        assertThat(transfers.search(null, false, false, 200)).isEqualTo(before);
    }

    @Test
    void aTransferIsListedAsProcessingOnlyUntilItSettles() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        TransferRecorded processing = record(NipResponseCode.TIMEOUT, NipResponseCode.APPROVED, now,
                now.plus(Duration.ofHours(1)));
        TransferRecorded settled = record(NipResponseCode.TIMEOUT, NipResponseCode.APPROVED, now.minusSeconds(60),
                now.minusSeconds(30));

        projection.catchUp();

        assertThat(transfers.search(null, false, true, 200)).extracting(TransferView::sessionId)
                .contains(processing.sessionId())
                .doesNotContain(settled.sessionId());
    }

    private TransferRecorded record(NipResponseCode reported, NipResponseCode actual) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        return record(reported, actual, now, now);
    }

    private TransferRecorded record(NipResponseCode reported, NipResponseCode actual, Instant occurredAt,
                                    Instant settlesAt) {
        long version = SettlementAccount.replay(events.loadAll()).version();
        TransferRecorded recorded = new TransferRecorded(String.valueOf(SESSIONS.incrementAndGet()), 7_700, reported,
                actual, occurredAt, settlesAt);
        events.append(version, recorded);
        return recorded;
    }
}
