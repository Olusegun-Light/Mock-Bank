package com.olusegunlight.mockbank.chaos;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mockbank.chaos")
public record ChaosProperties(boolean enabled, Long seed, double bankUnavailableRate, double pendingRate,
                              double timeoutRate, double lateSuccessRate, Duration maxLatency) {

    private static final double TOLERANCE = 1e-9;

    public ChaosProperties {
        requireRate("bank-unavailable-rate", bankUnavailableRate);
        requireRate("pending-rate", pendingRate);
        requireRate("timeout-rate", timeoutRate);
        requireRate("late-success-rate", lateSuccessRate);

        if (bankUnavailableRate + pendingRate + timeoutRate > 1.0 + TOLERANCE) {
            throw new IllegalArgumentException("mockbank.chaos fault rates must add up to 1 or less");
        }
        if (maxLatency == null) {
            maxLatency = Duration.ZERO;
        }
        if (maxLatency.isNegative()) {
            throw new IllegalArgumentException("mockbank.chaos.max-latency must not be negative");
        }
    }

    public static ChaosProperties disabled() {
        return new ChaosProperties(false, null, 0, 0, 0, 0, Duration.ZERO);
    }

    private static void requireRate(String name, double rate) {
        if (rate < 0 || rate > 1) {
            throw new IllegalArgumentException("mockbank.chaos." + name + " must be between 0 and 1");
        }
    }
}
