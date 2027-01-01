package com.olusegunlight.mockbank.settlement.controller;

import com.olusegunlight.mockbank.settlement.dto.SnapshotCheck;
import com.olusegunlight.mockbank.settlement.service.SnapshotVerifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1/admin/settlement", produces = MediaType.APPLICATION_JSON_VALUE)
public class SettlementAdminController {

    private final SnapshotVerifier verifier;

    public SettlementAdminController(SnapshotVerifier verifier) {
        this.verifier = verifier;
    }

    @GetMapping("/verify")
    SnapshotCheck verify() {
        return verifier.verify();
    }
}
