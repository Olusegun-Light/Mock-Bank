package com.olusegunlight.mockbank.settlement.repository;

import com.olusegunlight.mockbank.TestcontainersConfiguration;
import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryRequest;
import com.olusegunlight.mockbank.nip.dto.TransferRequest;
import com.olusegunlight.mockbank.nip.dto.TransferResponse;
import com.olusegunlight.mockbank.nip.service.NipService;
import com.olusegunlight.mockbank.settlement.domain.SettlementAccount;
import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class EventStorePersistenceTest {

    private static final AtomicLong SESSIONS = new AtomicLong(System.currentTimeMillis() * 1_000);

    @Autowired
    private EventStore events;

    @Autowired
    private NipService nip;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void aRecordedTransferComesBackExactlyAsItWasStored() {
        long version = SettlementAccount.replay(events.loadAll()).version();
        Instant at = Instant.now().truncatedTo(ChronoUnit.MICROS);
        TransferRecorded recorded = new TransferRecorded(nextSessionId(), 12_345, NipResponseCode.TIMEOUT,
                NipResponseCode.APPROVED, at);

        events.append(version, recorded);

        List<SettlementEvent> loaded = events.loadAll();
        assertThat(loaded).hasSize((int) version + 1).last().isEqualTo(recorded);
    }

    @Test
    void appendingAfterAnOutdatedVersionIsRejected() {
        long version = SettlementAccount.replay(events.loadAll()).version();
        events.append(version, transferOf(100));

        assertThatThrownBy(() -> events.append(version, transferOf(200)))
                .isInstanceOf(ConcurrentAppendException.class);
    }

    @Test
    void storedEventsCanNeverBeChangedOrDeleted() {
        assertThatThrownBy(() -> jdbc.sql("UPDATE settlement_events SET amount_minor = 1").update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM settlement_events").update())
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("append-only");
    }

    @Test
    void concurrentTransfersAreAllRecordedAndNoneIsLost() throws Exception {
        String ref = nip.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();
        long before = nip.settlementBalanceMinor();

        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<TransferResponse>> futures = IntStream.range(0, 8)
                    .mapToObj(i -> pool.submit(() -> nip.transfer(
                            new TransferRequest(nextSessionId(), ref, new BigDecimal("100.00"), "Load"))))
                    .toList();
            for (Future<TransferResponse> future : futures) {
                assertThat(future.get().responseCode()).isEqualTo("00");
            }
        }

        assertThat(nip.settlementBalanceMinor()).isEqualTo(before - 8 * 10_000);
        assertThat(jdbc.sql("SELECT COUNT(*) = MAX(version) FROM settlement_events").query(Boolean.class).single())
                .isTrue();
    }

    @Test
    void aRecordedTransferCanBeFoundBySessionId() {
        long version = SettlementAccount.replay(events.loadAll()).version();
        TransferRecorded recorded = transferOf(4_200);
        events.append(version, recorded);

        assertThat(events.findTransfer(recorded.sessionId())).get()
                .extracting(TransferRecorded::amountMinor).isEqualTo(4_200L);
        assertThat(events.findTransfer(nextSessionId())).isEmpty();
    }

    @Test
    void theSameSessionSentConcurrentlyMovesMoneyOnlyOnce() throws Exception {
        String ref = nip.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();
        String sessionId = nextSessionId();
        long before = nip.settlementBalanceMinor();

        List<String> codes;
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            List<Future<TransferResponse>> futures = IntStream.range(0, 4)
                    .mapToObj(i -> pool.submit(() -> nip.transfer(
                            new TransferRequest(sessionId, ref, new BigDecimal("100.00"), "Retry storm"))))
                    .toList();
            codes = new ArrayList<>();
            for (Future<TransferResponse> future : futures) {
                codes.add(future.get().responseCode());
            }
        }

        assertThat(codes).containsOnlyOnce("00").containsOnly("00", "26");
        assertThat(nip.settlementBalanceMinor()).isEqualTo(before - 10_000);
    }

    @Test
    void aSettlementTimeIsStoredWithTheTransfer() {
        long version = SettlementAccount.replay(events.loadAll()).version();
        Instant at = Instant.now().truncatedTo(ChronoUnit.MICROS);
        TransferRecorded recorded = new TransferRecorded(nextSessionId(), 5_000, NipResponseCode.TIMEOUT,
                NipResponseCode.APPROVED, at, at.plusSeconds(30));

        events.append(version, recorded);

        assertThat(events.findTransfer(recorded.sessionId())).contains(recorded);
    }

    private static TransferRecorded transferOf(long amountMinor) {
        return new TransferRecorded(nextSessionId(), amountMinor, NipResponseCode.APPROVED,
                NipResponseCode.APPROVED, Instant.now());
    }

    private static String nextSessionId() {
        return "%030d".formatted(SESSIONS.incrementAndGet());
    }
}
