package com.olusegunlight.mockbank.settlement.repository;

import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import java.util.List;

public interface EventStore {

    List<SettlementEvent> loadAll();

    void append(long expectedVersion, SettlementEvent event);
}
