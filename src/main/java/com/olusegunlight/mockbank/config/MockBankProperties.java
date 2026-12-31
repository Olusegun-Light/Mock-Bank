package com.olusegunlight.mockbank.config;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mockbank")
public record MockBankProperties(BigDecimal settlementOpeningBalance, Duration nameEnquiryValidity,
                                 int snapshotEvery) {

    public MockBankProperties {
        if (settlementOpeningBalance == null || settlementOpeningBalance.signum() < 0) {
            throw new IllegalArgumentException("mockbank.settlement-opening-balance must be set and not negative");
        }
        if (nameEnquiryValidity == null || !nameEnquiryValidity.isPositive()) {
            throw new IllegalArgumentException("mockbank.name-enquiry-validity must be set to positive");
        }
        if (snapshotEvery < 1) {
            throw new IllegalArgumentException("mockbank.snapshot-every must be at least 1");
        }
    }
}
