package com.olusegunlight.mockbank.nip.service;

import com.olusegunlight.mockbank.account.AccountDirectory;
import com.olusegunlight.mockbank.chaos.ChaosProperties;
import com.olusegunlight.mockbank.chaos.FaultInjector;
import com.olusegunlight.mockbank.config.MockBankProperties;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryRequest;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryResponse;
import com.olusegunlight.mockbank.nip.dto.TransferRequest;
import com.olusegunlight.mockbank.settlement.event.SettlementFunded;
import com.olusegunlight.mockbank.support.InMemoryEventStore;
import com.olusegunlight.mockbank.support.MutableClock;
import com.olusegunlight.mockbank.support.ScriptedRandom;
import org.junit.jupiter.api.Test;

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
    private final NipService nip = serviceWith(new FaultInjector(ChaosProperties.disabled(), new Random()));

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

    private NipService serviceWith(FaultInjector faults) {
        InMemoryEventStore events = new InMemoryEventStore(
                new SettlementFunded(1_000_000, clock.instant().minus(Duration.ofDays(1))));
        return new NipService(new AccountDirectory(), sessionIds,
                new MockBankProperties(new BigDecimal("10000.00"), Duration.ofMinutes(10)), clock, faults, events);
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
