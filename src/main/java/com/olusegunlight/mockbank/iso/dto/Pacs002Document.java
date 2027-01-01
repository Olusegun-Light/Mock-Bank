package com.olusegunlight.mockbank.iso.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import tools.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@JacksonXmlRootElement(localName = "Document")
@JsonPropertyOrder({"xmlns", "FIToFIPmtStsRpt"})
public record Pacs002Document(@JacksonXmlProperty(isAttribute = true, localName = "xmlns") String namespace,
                              @JsonProperty("FIToFIPmtStsRpt") StatusReport statusReport) {

    public static final String NAMESPACE = "urn:iso:std:iso:20022:tech:xsd:pacs.002.001.10";

    public Pacs002Document(StatusReport statusReport) {
        this(NAMESPACE, statusReport);
    }

    public record StatusReport(@JsonProperty("GrpHdr") GroupHeader groupHeader,
                               @JsonProperty("OrgnlGrpInfAndSts") OriginalGroup originalGroup,
                               @JsonProperty("TxInfAndSts") TransactionStatus transactionStatus) {
    }

    public record GroupHeader(@JsonProperty("MsgId") String messageId,
                              @JsonProperty("CreDtTm") String createdAt) {
    }

    public record OriginalGroup(@JsonProperty("OrgnlMsgId") String originalMessageId,
                                @JsonProperty("OrgnlMsgNmId") String originalMessageName) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record TransactionStatus(@JsonProperty("OrgnlEndToEndId") String originalEndToEndId,
                                    @JsonProperty("TxSts") String status,
                                    @JsonProperty("StsRsnInf") StatusReason reason) {
    }

    public record StatusReason(@JsonProperty("Rsn") Reason reason) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Reason(@JsonProperty("Cd") String code, @JsonProperty("Prtry") String proprietary) {
    }
}
