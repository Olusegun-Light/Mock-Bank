package com.olusegunlight.mockbank.settlement.event;

import java.time.Instant;

public record SettlementFunded(long amountMinor, Instant occurredAt) implements SettlementEvent {
}
