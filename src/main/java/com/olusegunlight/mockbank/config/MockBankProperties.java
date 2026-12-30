package com.olusegunlight.mockbank.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mockbank")
public record MockBankProperties(BigDecimal settlementOpeningBalance) {

    public MockBankProperties{
        if (settlementOpeningBalance == null || settlementOpeningBalance.signum() < 0 ) {
            throw new IllegalArgumentException("mockbank.settlement-opening-balance must be set and not negative");
        }
    }
}
