package com.olusegunlight.mockbank.nip.dto;

import java.math.BigDecimal;

public record SettlementBalanceResponse(long balanceMinor, BigDecimal balance) {
}
