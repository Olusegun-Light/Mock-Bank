package com.olusegunlight.mockbank.nip.controller;

import com.olusegunlight.mockbank.nip.dto.NameEnquiryRequest;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryResponse;
import com.olusegunlight.mockbank.nip.dto.SettlementBalanceResponse;
import com.olusegunlight.mockbank.nip.dto.StatusQueryRequest;
import com.olusegunlight.mockbank.nip.dto.TransferRequest;
import com.olusegunlight.mockbank.nip.dto.TransferResponse;
import com.olusegunlight.mockbank.nip.service.NipService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;

@RestController
@RequestMapping(value = "/api/v1/nip", produces = MediaType.APPLICATION_JSON_VALUE)
public class NipController {

    private final NipService nip;

    public NipController(NipService nip) {
        this.nip = nip;
    }

    @PostMapping("/name-enquiry")
    NameEnquiryResponse nameEnquiry(@Valid @RequestBody NameEnquiryRequest request) {
        return nip.nameEnquiry(request);
    }

    @PostMapping("/transfers")
    TransferResponse transfer(@Valid @RequestBody TransferRequest request) {
        return nip.transfer(request);
    }

    @PostMapping("/tsq")
    TransferResponse statusQuery(@Valid @RequestBody StatusQueryRequest request) {
        return nip.statusQuery(request.sessionId());
    }

    @GetMapping("/settlement-balance")
    SettlementBalanceResponse settlementBalance(@RequestParam(required = false) Instant at) {
        long minor = at == null ? nip.settlementBalanceMinor() : nip.settlementBalanceMinorAt(at);
        return new SettlementBalanceResponse(minor, BigDecimal.valueOf(minor, 2));
    }
}
