package com.olusegunlight.mockbank.nip.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record StatusQueryRequest(@NotNull @Pattern(regexp = "\\d{30}") String sessionId) {
}
