package com.olusegunlight.mockbank.settlement.service;

import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.settlement.domain.SettlementSnapshot;
import com.olusegunlight.mockbank.settlement.dto.SnapshotCheck;
import com.olusegunlight.mockbank.settlement.event.SettlementFunded;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import com.olusegunlight.mockbank.support.InMemoryEventStore;
import com.olusegunlight.mockbank.support.InMemorySnapshotStore;
import java.time.Instant;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SnapshotVerifierTest {

    private static final Instant NOW = Instant.parse("2026-12-31T09:00:00Z");

    private final InMemoryEventStore events = new InMemoryEventStore(
            new SettlementFunded(1_000_000, NOW),
            new TransferRecorded("1".repeat(30), 250_000, NipResponseCode.APPROVED, NipResponseCode.APPROVED, NOW),
            new TransferRecorded("2".repeat(30), 100_000, NipResponseCode.TIMEOUT, NipResponseCode.APPROVED, NOW));
    private final InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
    private final SnapshotVerifier verifier = new SnapshotVerifier(events, snapshots);

    @Test
    void aCorrectSnapshotMatchesAFullReplay() {
        snapshots.save(new SettlementSnapshot(2, 750_000));

        assertThat(verifier.verify()).isEqualTo(new SnapshotCheck(2, 650_000, 650_000, true));
    }

    @Test
    void aWrongSnapshotIsReported() {
        snapshots.save(new SettlementSnapshot(2, 999_999));

        SnapshotCheck check = verifier.verify();

        assertThat(check.matches()).isFalse();
        assertThat(check.balanceFromSnapshot()).isEqualTo(899_999);
        assertThat(check.balanceFromFullReplay()).isEqualTo(650_000);
    }

    @Test
    void withNoSnapshotBothWaysAreAFullReplay() {
        assertThat(verifier.verify()).isEqualTo(new SnapshotCheck(0, 650_000, 650_000, true));
    }
}

