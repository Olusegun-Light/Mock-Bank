package com.olusegunlight.mockbank.settlement.repository;

import com.olusegunlight.mockbank.settlement.domain.SettlementSnapshot;
import java.util.Optional;

public interface SnapshotStore {

    Optional<SettlementSnapshot> latest();

    void save(SettlementSnapshot snapshot);
}
