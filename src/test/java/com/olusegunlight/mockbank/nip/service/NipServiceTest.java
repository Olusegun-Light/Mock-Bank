package com.olusegunlight.mockbank.nip.service;

import com.olusegunlight.mockbank.account.AccountDirectory;
import com.olusegunlight.mockbank.chaos.ChaosProperties;
import com.olusegunlight.mockbank.chaos.FaultInjector;
import com.olusegunlight.mockbank.config.MockBankProperties;
import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryRequest;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryResponse;
import com.olusegunlight.mockbank.nip.dto.TransferRequest;
import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.event.SettlementFunded;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import com.olusegunlight.mockbank.settlement.repository.ConcurrentAppendException;
import com.olusegunlight.mockbank.support.InMemoryEventStore;
import com.olusegunlight.mockbank.support.MutableClock;
import com.olusegunlight.mockbank.support.ScriptedRandom;
import org.junit.jupiter.api.Test;
import com.olusegunlight.mockbank.settlement.domain.SettlementSnapshot;
import com.olusegunlight.mockbank.support.InMemorySnapshotStore;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class NipServiceTest {

    private final MutableClock clock =
            new MutableClock(Instant.parse("2026-12-30T09:15:00Z"), ZoneId.of("Africa/Lagos"));
    private final SessionIdGenerator sessionIds = new SessionIdGenerator(clock);
    private final NipService nip = serviceWith(disabledFaults());

    @Test
    void aKnownAccountReturnsItsNameAndASessionId() {
        NameEnquiryResponse response = nip.nameEnquiry(new NameEnquiryRequest("999001", "0123456789"));

        assertThat(response.responseCode()).isEqualTo("00");
        assertThat(response.accountName()).isEqualTo("TUNDE BAKARE");
        assertThat(response.sessionId()).matches("999999261230101500\\d{12}");
    }

    @Test
    void anUnknownAccountIsAnInvalidAccount() {
        NameEnquiryResponse response = nip.nameEnquiry(new NameEnquiryRequest("999001", "9999999999"));

        assertThat(response.responseCode()).isEqualTo("07");
        assertThat(response.sessionId()).isNull();
    }

    @Test
    void anApprovedTransferDebitsTheSettlementAccount() {
        String ref = enquire();

        assertThat(nip.transfer(transfer("1", ref, "2500.00")).responseCode()).isEqualTo("00");
        assertThat(nip.settlementBalanceMinor()).isEqualTo(750_000);
    }

    @Test
    void theSameSessionTwiceIsADuplicateAndMovesMoneyOnce() {
        String ref = enquire();

        nip.transfer(transfer("1", ref, "2500.00"));

        assertThat(nip.transfer(transfer("1", ref, "2500.00")).responseCode()).isEqualTo("26");
        assertThat(nip.settlementBalanceMinor()).isEqualTo(750_000);
    }

    @Test
    void moreThanTheSettlementBalanceIsInsufficientFunds() {
        String ref = enquire();

        assertThat(nip.transfer(transfer("1", ref, "10000.01")).responseCode()).isEqualTo("51");
        assertThat(nip.settlementBalanceMinor()).isEqualTo(1_000_000);
    }

    @Test
    void aTransferWithoutANameEnquiryIsInvalid() {
        assertThat(nip.transfer(transfer("1", "1".repeat(30), "10.00")).responseCode()).isEqualTo("12");
    }

    @Test
    void aNameEnquiryCanBeUsedUntilItExpires() {
        String ref = enquire();

        clock.advance(Duration.ofMinutes(9).plusSeconds(59));
        assertThat(nip.transfer(transfer("1", ref, "10.00")).responseCode()).isEqualTo("00");

        clock.advance(Duration.ofSeconds(1));
        assertThat(nip.transfer(transfer("2", ref, "10.00")).responseCode()).isEqualTo("12");
    }

    @Test
    void aPendingTransferThatLaterSucceedsSaysNineButMovesTheMoney() {
        NipService chaotic = serviceWith(faultsRolling(0.15, 0.20));
        String ref = chaotic.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();

        assertThat(chaotic.transfer(transfer("1", ref, "2500.00")).responseCode()).isEqualTo("09");
        assertThat(chaotic.settlementBalanceMinor()).isEqualTo(750_000);
    }

    @Test
    void aTimeoutThatNeverArrivedSaysNinetySevenAndMovesNothing() {
        NipService chaotic = serviceWith(faultsRolling(0.25, 0.80));
        String ref = chaotic.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();

        assertThat(chaotic.transfer(transfer("1", ref, "2500.00")).responseCode()).isEqualTo("97");
        assertThat(chaotic.settlementBalanceMinor()).isEqualTo(1_000_000);
    }

    @Test
    void anUnavailableBankMovesNothing() {
        NipService chaotic = serviceWith(faultsRolling(0.05));
        String ref = chaotic.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();

        assertThat(chaotic.transfer(transfer("1", ref, "2500.00")).responseCode()).isEqualTo("91");
        assertThat(chaotic.settlementBalanceMinor()).isEqualTo(1_000_000);
    }

    @Test
    void theBalanceCanBeReadAsItWasAtAnEarlierMoment() {
        String ref = enquire();
        nip.transfer(transfer("1", ref, "2500.00"));
        Instant afterFirst = clock.instant();

        clock.advance(Duration.ofMinutes(5));
        nip.transfer(transfer("2", ref, "1000.00"));

        assertThat(nip.settlementBalanceMinor()).isEqualTo(650_000);
        assertThat(nip.settlementBalanceMinorAt(afterFirst)).isEqualTo(750_000);
        assertThat(nip.settlementBalanceMinorAt(afterFirst.minusSeconds(1))).isEqualTo(1_000_000);
    }

    @Test
    void aTransferThatLosesARaceIsDecidedAgainOnTheNewBalance() {
        InMemoryEventStore events = new InMemoryEventStore(funded()) {
            private boolean raced;

            @Override
            public synchronized void append(long expectedVersion, SettlementEvent event) {
                if (!raced) {
                    raced = true;
                    super.append(expectedVersion, new TransferRecorded("4".repeat(30), 800_000,
                            NipResponseCode.APPROVED, NipResponseCode.APPROVED, clock.instant()));
                }
                super.append(expectedVersion, event);
            }
        };
        NipService racing = serviceWith(disabledFaults(), events);
        String ref = racing.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();

        assertThat(racing.transfer(transfer("1", ref, "2500.00")).responseCode()).isEqualTo("51");
        assertThat(racing.settlementBalanceMinor()).isEqualTo(200_000);
    }

    @Test
    void aTransferThatKeepsLosingRacesIsASystemMalfunctionAndIsNotRecorded() {
        InMemoryEventStore events = new InMemoryEventStore(funded()) {
            @Override
            public synchronized void append(long expectedVersion, SettlementEvent event) {
                throw new ConcurrentAppendException(expectedVersion, null);
            }
        };
        NipService losing = serviceWith(disabledFaults(), events);
        String ref = losing.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();

        assertThat(losing.transfer(transfer("1", ref, "2500.00")).responseCode()).isEqualTo("96");
        assertThat(events.loadAll()).hasSize(1);
    }

    @Test
    void aSnapshotIsSavedEveryFewEventsAndLaterReadsStartFromIt() {
        List<Long> loadedAfter = new ArrayList<>();
        InMemoryEventStore events = new InMemoryEventStore(funded()) {
            @Override
            public synchronized List<SettlementEvent> loadAfter(long version) {
                loadedAfter.add(version);
                return super.loadAfter(version);
            }
        };
        InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
        NipService service = serviceWith(disabledFaults(), events, snapshots);
        String ref = service.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();

        for (int i = 1; i <= 7; i++) {
            service.transfer(transfer(String.valueOf(i), ref, "100.00"));
        }

        assertThat(snapshots.latest()).contains(new SettlementSnapshot(6, 950_000));
        assertThat(service.settlementBalanceMinor()).isEqualTo(930_000);
        assertThat(loadedAfter.getLast()).isEqualTo(6);
    }

    @Test
    void aSnapshotThatCannotBeSavedNeverFailsATransfer() {
        InMemorySnapshotStore broken = new InMemorySnapshotStore() {
            @Override
            public void save(SettlementSnapshot snapshot) {
                throw new DataAccessResourceFailureException("snapshot table unavailable");
            }
        };
        NipService service = serviceWith(disabledFaults(), new InMemoryEventStore(funded()), broken);
        String ref = service.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();

        assertThat(service.transfer(transfer("1", ref, "100.00")).responseCode()).isEqualTo("00");
        assertThat(service.transfer(transfer("2", ref, "100.00")).responseCode()).isEqualTo("00");
        assertThat(service.settlementBalanceMinor()).isEqualTo(980_000);
    }

    @Test
    void aStatusQueryForASessionTheBankNeverSawIsNotFound() {
        assertThat(nip.statusQuery("5".repeat(30)).responseCode()).isEqualTo("25");
    }

    @Test
    void aStatusQueryForAnApprovedTransferAnswersStraightAway() {
        String ref = enquire();
        nip.transfer(transfer("1", ref, "100.00"));

        assertThat(nip.statusQuery("1".repeat(30)).responseCode()).isEqualTo("00");
    }

    @Test
    void aTimeoutIsInProgressUntilTheSettlementWindowPassesThenShowsWhatReallyHappened() {
        NipService chaotic = serviceWith(faultsRolling(0.25, 0.20));
        String ref = chaotic.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();
        assertThat(chaotic.transfer(transfer("1", ref, "2500.00")).responseCode()).isEqualTo("97");

        assertThat(chaotic.statusQuery("1".repeat(30)).responseCode()).isEqualTo("09");
        clock.advance(Duration.ofSeconds(29));
        assertThat(chaotic.statusQuery("1".repeat(30)).responseCode()).isEqualTo("09");
        clock.advance(Duration.ofSeconds(1));
        assertThat(chaotic.statusQuery("1".repeat(30)).responseCode()).isEqualTo("00");
    }

    @Test
    void aPendingTransferThatNeverWentThroughEndsUpFailed() {
        NipService chaotic = serviceWith(faultsRolling(0.15, 0.80));
        String ref = chaotic.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();
        assertThat(chaotic.transfer(transfer("1", ref, "2500.00")).responseCode()).isEqualTo("09");

        clock.advance(Duration.ofSeconds(30));

        assertThat(chaotic.statusQuery("1".repeat(30)).responseCode()).isEqualTo("91");
        assertThat(chaotic.settlementBalanceMinor()).isEqualTo(1_000_000);
    }

    private NipService serviceWith(FaultInjector faults) {
        return serviceWith(faults, new InMemoryEventStore(funded()));
    }

    private NipService serviceWith(FaultInjector faults, InMemoryEventStore events) {
        return serviceWith(faults, events, new InMemorySnapshotStore());
    }

    private NipService serviceWith(FaultInjector faults, InMemoryEventStore events, InMemorySnapshotStore snapshots) {
        MockBankProperties properties = new MockBankProperties(new BigDecimal("10000.00"), Duration.ofMinutes(10),
                Duration.ofSeconds(30), 3);
        return new NipService(new AccountDirectory(), sessionIds, properties, clock, faults, events, snapshots);
    }

    private SettlementFunded funded() {
        return new SettlementFunded(1_000_000, clock.instant().minus(Duration.ofDays(1)));
    }

    private static FaultInjector disabledFaults() {
        return new FaultInjector(ChaosProperties.disabled(), new Random());
    }


    private static FaultInjector faultsRolling(Double... rolls) {
        ChaosProperties chaos = new ChaosProperties(true, null, 0.10, 0.10, 0.10, 0.50, Duration.ZERO);
        return new FaultInjector(chaos, new ScriptedRandom(rolls));
    }

    private String enquire() {
        return nip.nameEnquiry(new NameEnquiryRequest("999001", "0123456789")).sessionId();
    }

    private static TransferRequest transfer(String session, String nameEnquiryRef, String amount) {
        return new TransferRequest(session.repeat(30), nameEnquiryRef, new BigDecimal(amount), "Test");
    }
}
