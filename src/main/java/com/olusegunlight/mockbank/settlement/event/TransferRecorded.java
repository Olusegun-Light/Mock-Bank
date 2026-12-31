package com.olusegunlight.mockbank.settlement.event;

import com.olusegunlight.mockbank.nip.NipResponseCode;
import java.time.Instant;

public record TransferRecorded(String sessionId, long amountMinor, NipResponseCode reported, NipResponseCode actual,
                               Instant occurredAt) implements SettlementEvent {

    public boolean movedMoney() {
        return actual == NipResponseCode.APPROVED;
    }

}
