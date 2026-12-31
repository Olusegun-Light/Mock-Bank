package com.olusegunlight.mockbank.settlement.event;

import java.time.Instant;

public sealed interface SettlementEvent permits SettlementFunded, TransferRecorded {

    Instant occurredAt();
}
