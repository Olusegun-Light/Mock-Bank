package com.olusegunlight.mockbank.settlement.domain;

import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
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
    void replayingFromASnapshotGivesTheSameStateAsReplayingEverything() {
        List<SettlementEvent> history = List.of(
                new SettlementFunded(1_000_000, NOW),
                recorded("1", 250_000, NipResponseCode.APPROVED, NipResponseCode.APPROVED),
                recorded("2", 100_000, NipResponseCode.TIMEOUT, NipResponseCode.APPROVED),
                recorded("3", 300_000, NipResponseCode.TIMEOUT, NipResponseCode.BANK_NOT_AVAILABLE));
        SettlementSnapshot afterTwo = SettlementAccount.replay(history.subList(0, 2)).snapshot();

        SettlementAccount fromSnapshot = SettlementAccount.replay(afterTwo, history.subList(2, 4));

        assertThat(fromSnapshot.snapshot()).isEqualTo(SettlementAccount.replay(history).snapshot());
        assertThat(afterTwo).isEqualTo(new SettlementSnapshot(2, 750_000));
    }

    private static TransferRecorded recorded(String session, long amountMinor, NipResponseCode reported,
                                             NipResponseCode actual) {
        return new TransferRecorded(session.repeat(30), amountMinor, reported, actual, NOW);
    }
}
