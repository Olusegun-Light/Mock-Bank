package com.olusegunlight.mockbank.settlement.repository;

import com.olusegunlight.mockbank.TestcontainersConfiguration;
import com.olusegunlight.mockbank.settlement.domain.SettlementAccount;
import com.olusegunlight.mockbank.settlement.domain.SettlementSnapshot;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SnapshotStorePersistenceTest {

    @Autowired
    private SnapshotStore snapshots;

    @Autowired
    private EventStore events;

    @Test
    void theNewestSnapshotIsTheOneReturned() {
        SettlementAccount account = SettlementAccount.replay(events.loadAll());

        snapshots.save(account.snapshot());

        assertThat(snapshots.latest()).contains(account.snapshot());
    }

    @Test
    void savingTheSameVersionTwiceKeepsTheFirst() {
        SettlementSnapshot current = SettlementAccount.replay(events.loadAll()).snapshot();
        snapshots.save(current);

        snapshots.save(new SettlementSnapshot(current.version(), 1));

        assertThat(snapshots.latest()).contains(current);
    }

    @Test
    void aSnapshotOfAVersionThatNeverHappenedIsRejected() {
        long future = SettlementAccount.replay(events.loadAll()).version() + 1_000;

        assertThatThrownBy(() -> snapshots.save(new SettlementSnapshot(future, 0)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
