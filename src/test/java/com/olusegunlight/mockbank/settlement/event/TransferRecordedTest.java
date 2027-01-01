package com.olusegunlight.mockbank.settlement.event;

import com.olusegunlight.mockbank.nip.NipResponseCode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransferRecordedTest {

    private static final Instant NOW = Instant.parse("2026-12-31T09:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(30);

    @Test
    void aTransferWithNoSettlementTimeIsFinalStraightAway() {
        TransferRecorded transfer = new TransferRecorded("1".repeat(30), 100, NipResponseCode.APPROVED,
                NipResponseCode.APPROVED, NOW);

        assertThat(transfer.settlesAt()).isEqualTo(NOW);
        assertThat(transfer.stateAt(NOW)).isEqualTo(TransferState.SETTLED);
        assertThat(transfer.statusAt(NOW)).isEqualTo(NipResponseCode.APPROVED);
    }

    @Test
    void anUnclearTransferIsProcessingUntilItSettles() {
        TransferRecorded transfer = new TransferRecorded("1".repeat(30), 100, NipResponseCode.TIMEOUT,
                NipResponseCode.APPROVED, NOW, LATER);

        assertThat(transfer.stateAt(LATER.minusMillis(1))).isEqualTo(TransferState.PROCESSING);
        assertThat(transfer.statusAt(LATER.minusMillis(1))).isEqualTo(NipResponseCode.IN_PROGRESS);
        assertThat(transfer.stateAt(LATER)).isEqualTo(TransferState.SETTLED);
        assertThat(transfer.statusAt(LATER)).isEqualTo(NipResponseCode.APPROVED);
    }

    @Test
    void aFailureOnlyShowsOnceTheTransferSettles() {
        TransferRecorded transfer = new TransferRecorded("1".repeat(30), 100, NipResponseCode.IN_PROGRESS,
                NipResponseCode.BANK_NOT_AVAILABLE, NOW, LATER);

        assertThat(transfer.statusAt(NOW)).isEqualTo(NipResponseCode.IN_PROGRESS);
        assertThat(transfer.stateAt(LATER)).isEqualTo(TransferState.FAILED);
        assertThat(transfer.statusAt(LATER)).isEqualTo(NipResponseCode.BANK_NOT_AVAILABLE);
    }

    @Test
    void aTransferCannotSettleBeforeItHappened() {
        assertThatThrownBy(() -> new TransferRecorded("1".repeat(30), 100, NipResponseCode.TIMEOUT,
                NipResponseCode.APPROVED, NOW, NOW.minusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void overTimeAStateOnlyEverMovesLegally() {
        TransferRecorded transfer = new TransferRecorded("1".repeat(30), 100, NipResponseCode.TIMEOUT,
                NipResponseCode.APPROVED, NOW, LATER);
        List<TransferState> seen = new ArrayList<>();
        for (Instant at = NOW; !at.isAfter(LATER.plusSeconds(30)); at = at.plus(Duration.ofSeconds(5))) {
            seen.add(transfer.stateAt(at));
        }

        for (int i = 1; i < seen.size(); i++) {
            assertThat(seen.get(i - 1).canMoveTo(seen.get(i))).isTrue();
        }
        assertThat(seen).startsWith(TransferState.PROCESSING).endsWith(TransferState.SETTLED);
    }
}
