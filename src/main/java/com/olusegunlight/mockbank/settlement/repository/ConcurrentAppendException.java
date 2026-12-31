package com.olusegunlight.mockbank.settlement.repository;

public class ConcurrentAppendException extends RuntimeException {

    public ConcurrentAppendException(long expectedVersion, Throwable cause) {
        super("Another event was appended after version " + expectedVersion, cause);
    }
}
