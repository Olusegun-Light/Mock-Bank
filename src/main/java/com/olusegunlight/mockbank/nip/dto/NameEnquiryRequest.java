package com.olusegunlight.mockbank.nip.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record NameEnquiryRequest(
        @NotNull @Pattern(regexp = "\\d{6}") String destinationBankCode,
        @NotNull @Pattern(regexp = "\\d{10}") String accountNumber) {
}
