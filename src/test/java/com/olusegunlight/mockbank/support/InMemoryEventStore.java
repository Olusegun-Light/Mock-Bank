package com.olusegunlight.mockbank.support;

import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.repository.ConcurrentAppendException;
import com.olusegunlight.mockbank.settlement.repository.EventStore;
import java.util.ArrayList;
import java.util.List;

public class InMemoryEventStore implements EventStore {

    private final List<SettlementEvent> events = new ArrayList<>();

    public InMemoryEventStore(SettlementEvent... initial) {
        events.addAll(List.of(initial));
    }

    @Override
    public synchronized List<SettlementEvent> loadAll() {
        return List.copyOf(events);
    }

    @Override
    public synchronized void append(long expectedVersion, SettlementEvent event) {
        if (expectedVersion != events.size()) {
            throw new ConcurrentAppendException(expectedVersion, null);
        }
        events.add(event);
    }
}
