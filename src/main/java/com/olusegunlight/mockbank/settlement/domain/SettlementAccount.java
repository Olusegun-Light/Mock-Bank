package com.olusegunlight.mockbank.settlement.domain;

import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.event.SettlementFunded;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import java.util.List;

public final class SettlementAccount {

    private long balanceMinor;
    private long version;

    private SettlementAccount(SettlementSnapshot from) {
        this.balanceMinor = from.balanceMinor();
        this.version = from.version();
    }

    public static SettlementAccount replay(List<SettlementEvent> events) {
        return replay(SettlementSnapshot.EMPTY, events);
    }

    public static SettlementAccount replay(SettlementSnapshot from, List<SettlementEvent> eventsAfter) {
        SettlementAccount account = new SettlementAccount(from);
        eventsAfter.forEach(account::apply);
        return account;
    }

    private void apply(SettlementEvent event) {
        switch (event) {
            case SettlementFunded funded -> balanceMinor += funded.amountMinor();
            case TransferRecorded transfer -> {
                if (transfer.movedMoney()) {
                    balanceMinor -= transfer.amountMinor();
                }
            }
        }
        version++;
    }

    public long balanceMinor() {
        return balanceMinor;
    }

    public long version() {
        return version;
    }

    public SettlementSnapshot snapshot() {
        return new SettlementSnapshot(version, balanceMinor);
    }
}
