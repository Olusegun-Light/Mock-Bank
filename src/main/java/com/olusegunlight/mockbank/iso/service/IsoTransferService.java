package com.olusegunlight.mockbank.iso.service;

import com.olusegunlight.mockbank.iso.dto.Pacs002Document;
import com.olusegunlight.mockbank.iso.dto.Pacs002Document.GroupHeader;
import com.olusegunlight.mockbank.iso.dto.Pacs002Document.OriginalGroup;
import com.olusegunlight.mockbank.iso.dto.Pacs002Document.Reason;
import com.olusegunlight.mockbank.iso.dto.Pacs002Document.StatusReason;
import com.olusegunlight.mockbank.iso.dto.Pacs002Document.StatusReport;
import com.olusegunlight.mockbank.iso.dto.Pacs002Document.TransactionStatus;
import com.olusegunlight.mockbank.iso.dto.Pacs008Document;
import com.olusegunlight.mockbank.iso.dto.Pacs028Document;
import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryRequest;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryResponse;
import com.olusegunlight.mockbank.nip.dto.TransferRequest;
import com.olusegunlight.mockbank.nip.service.NipService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class IsoTransferService {

    static final String PACS_008 = "pacs.008.001.08";
    static final String PACS_028 = "pacs.028.001.03";
    private static final String UNSUPPORTED_CURRENCY = "AM03";
    private static final String INVALID_AMOUNT = "AM12";

    private final NipService nip;
    private final Clock clock;

    public IsoTransferService(NipService nip, Clock clock) {
        this.nip = nip;
        this.clock = clock;
    }

    public Pacs002Document credit(Pacs008Document document) {
        String messageId = document.creditTransfer().groupHeader().messageId();
        Pacs008Document.Transaction transaction = document.creditTransfer().transaction();
        String endToEndId = transaction.paymentId().endToEndId();

        if (!"NGN".equals(transaction.amount().currency())) {
            return report(messageId, PACS_008, endToEndId, "RJCT", new Reason(UNSUPPORTED_CURRENCY, null));
        }
        BigDecimal amount = new BigDecimal(transaction.amount().value());
        if (amount.signum() <= 0) {
            return report(messageId, PACS_008, endToEndId, "RJCT", new Reason(INVALID_AMOUNT, null));
        }
        NameEnquiryResponse enquiry = nip.nameEnquiry(new NameEnquiryRequest(
                transaction.creditorAgent().institution().clearingMember().memberId(),
                transaction.creditorAccount().id().other().id()));
        if (!NipResponseCode.APPROVED.code().equals(enquiry.responseCode())) {
            return report(messageId, PACS_008, endToEndId, code(enquiry.responseCode()));
        }
        String narration = transaction.remittanceInfo() == null ? null : transaction.remittanceInfo().unstructured();
        String result = nip.transfer(new TransferRequest(endToEndId, enquiry.sessionId(), amount, narration))
                .responseCode();
        return report(messageId, PACS_008, endToEndId, code(result));
    }

    public Pacs002Document statusQuery(Pacs028Document document) {
        String messageId = document.statusRequest().groupHeader().messageId();
        String endToEndId = document.statusRequest().transaction().originalEndToEndId();
        String result = nip.statusQuery(endToEndId).responseCode();
        return report(messageId, PACS_028, endToEndId, code(result));
    }

    private Pacs002Document report(String messageId, String messageName, String endToEndId, NipResponseCode code) {
        String status = switch (code.outcome()) {
            case SUCCESS -> "ACSC";
            case FAILED -> "RJCT";
            case UNKNOWN -> "PDNG";
        };
        Reason reason = code.outcome() == NipResponseCode.Outcome.SUCCESS ? null : new Reason(null, code.code());
        return report(messageId, messageName, endToEndId, status, reason);
    }

    private Pacs002Document report(String messageId, String messageName, String endToEndId, String status,
                                   Reason reason) {
        GroupHeader header = new GroupHeader(UUID.randomUUID().toString().replace("-", ""),
                OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS).toString());
        TransactionStatus transaction = new TransactionStatus(endToEndId, status,
                reason == null ? null : new StatusReason(reason));
        return new Pacs002Document(new StatusReport(header, new OriginalGroup(messageId, messageName), transaction));
    }

    private static NipResponseCode code(String code) {
        return NipResponseCode.fromCode(code)
                .orElseThrow(() -> new IllegalStateException("Unknown response code " + code));
    }
}
