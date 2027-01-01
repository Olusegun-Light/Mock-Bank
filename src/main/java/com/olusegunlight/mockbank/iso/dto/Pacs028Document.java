package com.olusegunlight.mockbank.iso.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record Pacs028Document(@JsonProperty("FIToFIPmtStsReq") @Valid @NotNull StatusRequest statusRequest) {

    public record StatusRequest(@JsonProperty("GrpHdr") @Valid @NotNull GroupHeader groupHeader,
                                @JsonProperty("TxInf") @Valid @NotNull TransactionInfo transaction) {
    }

    public record GroupHeader(@JsonProperty("MsgId") @NotBlank @Size(max = 35) String messageId) {
    }

    public record TransactionInfo(
            @JsonProperty("OrgnlEndToEndId") @NotNull @Pattern(regexp = "\\d{30}") String originalEndToEndId) {
    }
}
