package com.olusegunlight.mockbank.transferview.dto;

import java.time.Instant;

public record TransferView(String sessionId, long amountMinor, String reportedCode, String actualCode,
                           Instant occurredAt, Instant settlesAt) {

    public boolean reportedDifferently() {
        return !reportedCode.equals(actualCode);
    }
}
