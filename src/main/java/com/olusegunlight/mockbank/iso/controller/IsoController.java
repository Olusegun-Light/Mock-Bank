package com.olusegunlight.mockbank.iso.controller;

import com.olusegunlight.mockbank.iso.dto.Pacs002Document;
import com.olusegunlight.mockbank.iso.dto.Pacs008Document;
import com.olusegunlight.mockbank.iso.dto.Pacs028Document;
import com.olusegunlight.mockbank.iso.service.IsoTransferService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/iso")
public class IsoController {

    private final IsoTransferService iso;

    public IsoController(IsoTransferService iso) {
        this.iso = iso;
    }

    @PostMapping(value = "/pacs008", consumes = MediaType.APPLICATION_XML_VALUE,
            produces = MediaType.APPLICATION_XML_VALUE)
    Pacs002Document credit(@Valid @RequestBody Pacs008Document document) {
        return iso.credit(document);
    }

    @PostMapping(value = "/pacs028", consumes = MediaType.APPLICATION_XML_VALUE,
            produces = MediaType.APPLICATION_XML_VALUE)
    Pacs002Document statusQuery(@Valid @RequestBody Pacs028Document document) {
        return iso.statusQuery(document);
    }
}
