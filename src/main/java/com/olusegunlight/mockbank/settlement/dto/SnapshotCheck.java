package com.olusegunlight.mockbank.settlement.dto;

public record SnapshotCheck(long snapshotVersion, long balanceFromSnapshot, long balanceFromFullReplay,
                            boolean matches) {
}
