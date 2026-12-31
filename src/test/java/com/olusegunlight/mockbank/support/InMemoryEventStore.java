package com.olusegunlight.mockbank.support;

import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import com.olusegunlight.mockbank.settlement.repository.ConcurrentAppendException;
import com.olusegunlight.mockbank.settlement.repository.EventStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class InMemoryEventStore implements EventStore {

    private final List<SettlementEvent> events = new ArrayList<>();

    public InMemoryEventStore(SettlementEvent... initial) {
        events.addAll(List.of(initial));
    }

    @Override
    public synchronized List<SettlementEvent> loadAfter(long version) {
        return List.copyOf(events.subList((int) version, events.size()));
    }

    @Override
    public synchronized Optional<TransferRecorded> findTransfer(String sessionId) {
        for (SettlementEvent event : events) {
            if (event instanceof TransferRecorded transfer && transfer.sessionId().equals(sessionId)) {
                return Optional.of(transfer);
            }
        }
        return Optional.empty();
    }

    @Override
    public synchronized void append(long expectedVersion, SettlementEvent event) {
        boolean duplicateSession = event instanceof TransferRecorded transfer
                && findTransfer(transfer.sessionId()).isPresent();
        if (expectedVersion != events.size() || duplicateSession) {
            throw new ConcurrentAppendException(expectedVersion, null);
        }
        events.add(event);
    }
}
