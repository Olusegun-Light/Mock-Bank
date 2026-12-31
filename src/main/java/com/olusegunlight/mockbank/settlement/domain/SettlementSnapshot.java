package com.olusegunlight.mockbank.settlement.domain;

public record SettlementSnapshot(long version, long balanceMinor) {

    public static final SettlementSnapshot EMPTY = new SettlementSnapshot(0, 0);
}
