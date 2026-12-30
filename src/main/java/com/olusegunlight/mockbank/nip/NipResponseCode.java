package com.olusegunlight.mockbank.nip;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum NipResponseCode {

    APPROVED("00", "Approved or completed successfully", Outcome.SUCCESS),
    STATUS_UNKNOWN("01", "Status unknown, please wait for settlement report", Outcome.UNKNOWN),
    INVALID_ACCOUNT("07", "Invalid account", Outcome.FAILED),
    IN_PROGRESS("09", "Request processing in progress", Outcome.UNKNOWN),
    INVALID_TRANSACTION("12", "Invalid transaction", Outcome.FAILED),
    NOT_FOUND("25", "Unable to locate record", Outcome.FAILED),
    DUPLICATE("26", "Duplicate record", Outcome.UNKNOWN),
    INSUFFICIENT_FUNDS("51", "No sufficient funds", Outcome.FAILED),
    BANK_NOT_AVAILABLE("91", "Beneficiary bank not available", Outcome.FAILED),
    SYSTEM_MALFUNCTION("96", "System malfunction", Outcome.UNKNOWN),
    TIMEOUT("97", "Timeout waiting for response from destination", Outcome.UNKNOWN);


    public enum Outcome {
        SUCCESS,
        FAILED,
        UNKNOWN
    }

    private static final Map<String, NipResponseCode> BY_CODE = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(NipResponseCode::code,
                    Function.identity()));

    private final String code;
    private final String description;
    private final Outcome outcome;

    NipResponseCode(String code, String description, Outcome outcome) {
        this.code = code;
        this.description = description;
        this.outcome = outcome;
    }

    public String code() {
        return code;
    }

    public String description() {
        return description;
    }

    public Outcome outcome() {
        return outcome;
    }

    public boolean isFinal() {
        return outcome != Outcome.UNKNOWN;
    }

    public boolean requiresStatusQuery() {
        return  !isFinal();
    }

    public static Optional<NipResponseCode> fromCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_CODE.get(code));
    }

    public static Outcome outcomeOf(String code) {
        return fromCode(code).map(NipResponseCode::outcome).orElse(Outcome.UNKNOWN);
    }
}
