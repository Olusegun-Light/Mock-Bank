package com.olusegunlight.mockbank.settlement.service;

import com.olusegunlight.mockbank.config.MockBankProperties;
import com.olusegunlight.mockbank.settlement.event.SettlementFunded;
import com.olusegunlight.mockbank.settlement.repository.ConcurrentAppendException;
import com.olusegunlight.mockbank.settlement.repository.EventStore;
import java.time.Clock;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class SettlementFunding implements ApplicationRunner {

    private final EventStore events;
    private final MockBankProperties properties;
    private final Clock clock;

    public SettlementFunding(EventStore events, MockBankProperties properties, Clock clock) {
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!events.loadAll().isEmpty()) {
            return;
        }
        long openingMinor = properties.settlementOpeningBalance().movePointRight(2).longValueExact();
        try {
            events.append(0, new SettlementFunded(openingMinor, clock.instant()));
        } catch (ConcurrentAppendException e) {
            // another instance funded the account first
        }
    }
}
