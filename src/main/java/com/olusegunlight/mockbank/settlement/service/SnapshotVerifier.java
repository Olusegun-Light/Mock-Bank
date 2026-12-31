package com.olusegunlight.mockbank.settlement.service;

import com.olusegunlight.mockbank.settlement.domain.SettlementAccount;
import com.olusegunlight.mockbank.settlement.domain.SettlementSnapshot;
import com.olusegunlight.mockbank.settlement.dto.SnapshotCheck;
import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.repository.EventStore;
import com.olusegunlight.mockbank.settlement.repository.SnapshotStore;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SnapshotVerifier {

    private final EventStore events;
    private final SnapshotStore snapshots;

    public SnapshotVerifier(EventStore events, SnapshotStore snapshots) {
        this.events = events;
        this.snapshots = snapshots;
    }

    public SnapshotCheck verify() {
        List<SettlementEvent> all = events.loadAll();
        SettlementSnapshot snapshot = snapshots.latest().orElse(SettlementSnapshot.EMPTY);
        SettlementAccount fromSnapshot = SettlementAccount.replay(snapshot, all.subList((int) snapshot.version(),
                all.size()));
        SettlementAccount fromScratch = SettlementAccount.replay(all);
        return new SnapshotCheck(snapshot.version(), fromSnapshot.balanceMinor(), fromScratch.balanceMinor(),
                fromSnapshot.snapshot().equals(fromScratch.snapshot()));
    }
}
