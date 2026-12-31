package com.olusegunlight.mockbank.settlement.domain;

import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.settlement.event.SettlementFunded;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SettlementAccountTest {

    private static final Instant NOW = Instant.parse("2026-12-31T09:00:00Z");

    @Test
    void anAccountWithNoEventsIsEmptyAtVersionZero() {
        SettlementAccount account = SettlementAccount.replay(List.of());

        assertThat(account.balanceMinor()).isZero();
        assertThat(account.version()).isZero();
    }

    @Test
    void onlyTransfersThatActuallyMovedMoneyReduceTheBalance() {
        SettlementAccount account = SettlementAccount.replay(List.of(
                new SettlementFunded(1_000_000, NOW),
                recorded("1", 250_000, NipResponseCode.APPROVED, NipResponseCode.APPROVED),
                recorded("2", 100_000, NipResponseCode.TIMEOUT, NipResponseCode.APPROVED),
                recorded("3", 300_000, NipResponseCode.TIMEOUT, NipResponseCode.BANK_NOT_AVAILABLE),
                recorded("4", 50_000, NipResponseCode.INSUFFICIENT_FUNDS, NipResponseCode.INSUFFICIENT_FUNDS)));

        assertThat(account.balanceMinor()).isEqualTo(650_000);
        assertThat(account.version()).isEqualTo(5);
    }

    @Test
    void everyRecordedTransferCanBeFoundBySessionId() {
        SettlementAccount account = SettlementAccount.replay(List.of(
                new SettlementFunded(1_000_000, NOW),
                recorded("3", 300_000, NipResponseCode.TIMEOUT, NipResponseCode.BANK_NOT_AVAILABLE)));

        assertThat(account.transfer("3".repeat(30))).get()
                .extracting(TransferRecorded::actual).isEqualTo(NipResponseCode.BANK_NOT_AVAILABLE);
        assertThat(account.transfer("9".repeat(30))).isEmpty();
    }

    private static TransferRecorded recorded(String session, long amountMinor, NipResponseCode reported,
                                             NipResponseCode actual) {
        return new TransferRecorded(session.repeat(30), amountMinor, reported, actual, NOW);
    }
}
