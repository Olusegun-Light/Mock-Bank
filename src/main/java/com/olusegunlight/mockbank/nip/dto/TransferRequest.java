package com.olusegunlight.mockbank.nip.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record TransferRequest(
        @NotNull @Pattern(regexp = "\\d{30}") String sessionId,
        @NotNull @Pattern(regexp = "\\d{30}") String nameEnquiryRef,
        @NotNull @Positive @Digits(integer = 13, fraction = 2) BigDecimal amount,
        @Size(max = 100) String narration) {
}
