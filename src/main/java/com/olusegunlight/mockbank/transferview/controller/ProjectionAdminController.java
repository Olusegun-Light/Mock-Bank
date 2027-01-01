package com.olusegunlight.mockbank.transferview.controller;

import com.olusegunlight.mockbank.transferview.dto.ProjectionStatus;
import com.olusegunlight.mockbank.transferview.service.TransferViewProjection;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1/admin/projections/transfer-view", produces = MediaType.APPLICATION_JSON_VALUE)
public class ProjectionAdminController {

    private final TransferViewProjection projection;

    public ProjectionAdminController(TransferViewProjection projection) {
        this.projection = projection;
    }

    @GetMapping
    ProjectionStatus status() {
        return projection.status();
    }

    @PostMapping("/rebuild")
    ProjectionStatus rebuild() {
        return projection.rebuild();
    }
}
