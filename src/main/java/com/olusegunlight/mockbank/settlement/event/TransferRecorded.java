package com.olusegunlight.mockbank.settlement.event;

import com.olusegunlight.mockbank.nip.NipResponseCode;
import java.time.Instant;

public record TransferRecorded(String sessionId, long amountMinor, NipResponseCode reported, NipResponseCode actual,
                               Instant occurredAt, Instant settlesAt) implements SettlementEvent {

    public TransferRecorded {
        if (settlesAt == null) {
            settlesAt = occurredAt;
        }
        if (settlesAt.isBefore(occurredAt)) {
            throw new IllegalArgumentException("A transfer cannot settle before it happened");
        }
    }

    public TransferRecorded(String sessionId, long amountMinor, NipResponseCode reported, NipResponseCode actual,
                            Instant occurredAt) {
        this(sessionId, amountMinor, reported, actual, occurredAt, occurredAt);
    }

    public boolean movedMoney() {
        return actual == NipResponseCode.APPROVED;
    }

    public TransferState stateAt(Instant now) {
        if (now.isBefore(settlesAt)) {
            return TransferState.PROCESSING;
        }
        return movedMoney() ? TransferState.SETTLED : TransferState.FAILED;
    }

    public NipResponseCode statusAt(Instant now) {
        return stateAt(now) == TransferState.PROCESSING ? NipResponseCode.IN_PROGRESS : actual;
    }
}
