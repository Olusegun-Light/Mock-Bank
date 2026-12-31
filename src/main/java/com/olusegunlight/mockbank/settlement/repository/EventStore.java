package com.olusegunlight.mockbank.settlement.repository;

import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import java.util.List;
import java.util.Optional;

public interface EventStore {

    List<SettlementEvent> loadAfter(long version);

    default List<SettlementEvent> loadAll() {
        return loadAfter(0);
    }

    Optional<TransferRecorded> findTransfer(String sessionId);

    void append(long expectedVersion, SettlementEvent event);
}
