package com.olusegunlight.mockbank.transferview.controller;

import com.olusegunlight.mockbank.transferview.dto.TransferView;
import com.olusegunlight.mockbank.transferview.repository.TransferViewRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1/transfers", produces = MediaType.APPLICATION_JSON_VALUE)
public class TransferViewController {

    private final TransferViewRepository transfers;

    public TransferViewController(TransferViewRepository transfers) {
        this.transfers = transfers;
    }

    @GetMapping
    List<TransferView> search(@RequestParam(required = false) @Pattern(regexp = "\\d{2}") String reportedCode,
                              @RequestParam(defaultValue = "false") boolean reportedDifferentlyOnly,
                              @RequestParam(defaultValue = "false") boolean processingOnly,
                              @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return transfers.search(reportedCode, reportedDifferentlyOnly, processingOnly, limit);
    }
}
