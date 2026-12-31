package com.olusegunlight.mockbank.chaos;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import java.time.Duration;

public record ChaosSettingsRequest(
        boolean enabled,
        @DecimalMin("0") @DecimalMax("1") double bankUnavailableRate,
        @DecimalMin("0") @DecimalMax("1") double pendingRate,
        @DecimalMin("0") @DecimalMax("1") double timeoutRate,
        @DecimalMin("0") @DecimalMax("1") double lateSuccessRate,
        @Min(0) long maxLatencyMillis) {

    ChaosProperties toProperties(Long seed) {
        return new ChaosProperties(enabled, seed, bankUnavailableRate, pendingRate, timeoutRate, lateSuccessRate,
                Duration.ofMillis(maxLatencyMillis));
    }
}
