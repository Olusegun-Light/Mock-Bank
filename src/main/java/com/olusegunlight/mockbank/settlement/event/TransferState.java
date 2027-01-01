package com.olusegunlight.mockbank.settlement.event;

public enum TransferState {
    PROCESSING,
    SETTLED,
    FAILED;

    public boolean isTerminal() {
        return this != PROCESSING;
    }

    public boolean canMoveTo(TransferState next) {
        return switch (this) {
            case PROCESSING -> true;
            case SETTLED, FAILED -> next == this;
        };
    }
}
