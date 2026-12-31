package com.olusegunlight.mockbank.transferview.dto;

public record ProjectionStatus(String name, long checkpoint, long latestVersion, long lag) {
}
