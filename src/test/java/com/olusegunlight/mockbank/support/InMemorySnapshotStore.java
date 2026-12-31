package com.olusegunlight.mockbank.support;

import com.olusegunlight.mockbank.settlement.domain.SettlementSnapshot;
import com.olusegunlight.mockbank.settlement.repository.SnapshotStore;
import java.util.Comparator;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

public class InMemorySnapshotStore implements SnapshotStore {

    private final CopyOnWriteArrayList<SettlementSnapshot> snapshots = new CopyOnWriteArrayList<>();

    @Override
    public Optional<SettlementSnapshot> latest() {
        return snapshots.stream().max(Comparator.comparingLong(SettlementSnapshot::version));
    }

    @Override
    public void save(SettlementSnapshot snapshot) {
        snapshots.addIfAbsent(snapshot);
    }
}
