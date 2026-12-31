package com.olusegunlight.mockbank.settlement.domain;

import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.event.SettlementFunded;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class SettlementAccount {

    private final Map<String, TransferRecorded> transfers = new HashMap<>();
    private long balanceMinor;
    private long version;

    private SettlementAccount() {
    }

    public static SettlementAccount replay(List<SettlementEvent> events) {
        SettlementAccount account = new SettlementAccount();
        events.forEach(account::apply);
        return account;
    }

    private void apply(SettlementEvent event) {
        switch (event) {
            case SettlementFunded funded -> balanceMinor += funded.amountMinor();
            case TransferRecorded transfer -> {
                transfers.put(transfer.sessionId(), transfer);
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

    public Optional<TransferRecorded> transfer(String sessionId) {
        return Optional.ofNullable(transfers.get(sessionId));
    }
}
