package com.olusegunlight.mockbank.iso.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import tools.jackson.dataformat.xml.annotation.JacksonXmlText;

public record Pacs008Document(@JsonProperty("FIToFICstmrCdtTrf") @Valid @NotNull CreditTransfer creditTransfer) {

    public record CreditTransfer(@JsonProperty("GrpHdr") @Valid @NotNull GroupHeader groupHeader,
                                 @JsonProperty("CdtTrfTxInf") @Valid @NotNull Transaction transaction) {
    }

    public record GroupHeader(@JsonProperty("MsgId") @NotBlank @Size(max = 35) String messageId) {
    }

    public record Transaction(@JsonProperty("PmtId") @Valid @NotNull PaymentId paymentId,
                              @JsonProperty("IntrBkSttlmAmt") @Valid @NotNull Amount amount,
                              @JsonProperty("CdtrAgt") @Valid @NotNull Agent creditorAgent,
                              @JsonProperty("CdtrAcct") @Valid @NotNull Account creditorAccount,
                              @JsonProperty("RmtInf") RemittanceInfo remittanceInfo) {
    }

    public record PaymentId(@JsonProperty("EndToEndId") @NotNull @Pattern(regexp = "\\d{30}") String endToEndId) {
    }

    public static final class Amount {
        @JacksonXmlProperty(isAttribute = true, localName = "Ccy")
        @NotBlank
        private String currency;

        @JacksonXmlText
        @NotNull
        @Pattern(regexp = "\\d{1,13}(\\.\\d{1,2})?")
        private String value;

        public String currency() {
            return currency;
        }

        public String value() {
            return value;
        }
    }

    public record Agent(@JsonProperty("FinInstnId") @Valid @NotNull Institution institution) {
    }

    public record Institution(@JsonProperty("ClrSysMmbId") @Valid @NotNull ClearingMember clearingMember) {
    }

    public record ClearingMember(@JsonProperty("MmbId") @NotNull @Pattern(regexp = "\\d{6}") String memberId) {
    }

    public record Account(@JsonProperty("Id") @Valid @NotNull AccountId id) {
    }

    public record AccountId(@JsonProperty("Othr") @Valid @NotNull OtherId other) {
    }

    public record OtherId(@JsonProperty("Id") @NotNull @Pattern(regexp = "\\d{10}") String id) {
    }

    public record RemittanceInfo(@JsonProperty("Ustrd") @Size(max = 100) String unstructured) {
    }
}
