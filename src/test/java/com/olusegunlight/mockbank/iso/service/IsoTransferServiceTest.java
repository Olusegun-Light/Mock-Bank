package com.olusegunlight.mockbank.iso.service;

import com.olusegunlight.mockbank.iso.dto.Pacs002Document;
import com.olusegunlight.mockbank.iso.dto.Pacs002Document.TransactionStatus;
import com.olusegunlight.mockbank.iso.dto.Pacs008Document;
import com.olusegunlight.mockbank.iso.dto.Pacs028Document;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryRequest;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryResponse;
import com.olusegunlight.mockbank.nip.dto.TransferRequest;
import com.olusegunlight.mockbank.nip.dto.TransferResponse;
import com.olusegunlight.mockbank.nip.service.NipService;
import com.olusegunlight.mockbank.support.IsoXml;
import org.junit.jupiter.api.Test;
import tools.jackson.dataformat.xml.XmlMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class IsoTransferServiceTest {

    private static final String SESSION = "1".repeat(30);
    private static final String ENQUIRY = "2".repeat(30);

    private final NipService nip = mock(NipService.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-31T09:00:00Z"), ZoneId.of("Africa/Lagos"));
    private final IsoTransferService iso = new IsoTransferService(nip, clock);

    @Test
    void anApprovedCreditIsReportedAsSettledWithNoReason() {
        knownAccount();
        when(nip.transfer(any())).thenReturn(new TransferResponse(SESSION, "00", "Approved"));

        Pacs002Document report = iso.credit(pacs008("NGN", "1500.50"));

        assertThat(status(report)).isEqualTo(new TransactionStatus(SESSION, "ACSC", null));
        assertThat(report.statusReport().originalGroup().originalMessageId()).isEqualTo("MSG-1");
        assertThat(report.statusReport().groupHeader().createdAt()).isEqualTo("2026-12-31T10:00+01:00");
        verify(nip).transfer(new TransferRequest(SESSION, ENQUIRY, new BigDecimal("1500.50"), "Rent"));
    }

    @Test
    void aFailedCreditIsRejectedWithTheNipCodeAsTheReason() {
        knownAccount();
        when(nip.transfer(any())).thenReturn(new TransferResponse(SESSION, "51", "No sufficient funds"));

        TransactionStatus status = status(iso.credit(pacs008("NGN", "1500.50")));

        assertThat(status.status()).isEqualTo("RJCT");
        assertThat(status.reason().reason().proprietary()).isEqualTo("51");
    }

    @Test
    void anUnclearCreditIsReportedAsPending() {
        knownAccount();
        when(nip.transfer(any())).thenReturn(new TransferResponse(SESSION, "97", "Timeout"));

        TransactionStatus status = status(iso.credit(pacs008("NGN", "1500.50")));

        assertThat(status.status()).isEqualTo("PDNG");
        assertThat(status.reason().reason().proprietary()).isEqualTo("97");
    }

    @Test
    void anUnknownAccountIsRejectedWithoutATransfer() {
        when(nip.nameEnquiry(any())).thenReturn(new NameEnquiryResponse(null, "999001", "0123456789", null, "07"));

        TransactionStatus status = status(iso.credit(pacs008("NGN", "1500.50")));

        assertThat(status.status()).isEqualTo("RJCT");
        assertThat(status.reason().reason().proprietary()).isEqualTo("07");
        verify(nip).nameEnquiry(new NameEnquiryRequest("999001", "0123456789"));
    }

    @Test
    void aForeignCurrencyOrAZeroAmountIsRejectedBeforeTheBankIsAsked() {
        assertThat(status(iso.credit(pacs008("USD", "10.00"))).reason().reason().code()).isEqualTo("AM03");
        assertThat(status(iso.credit(pacs008("NGN", "0.00"))).reason().reason().code()).isEqualTo("AM12");
        verifyNoInteractions(nip);
    }

    @Test
    void aStatusRequestIsAnsweredFromTheTransferState() {
        when(nip.statusQuery(SESSION)).thenReturn(new TransferResponse(SESSION, "09", "In progress"));

        Pacs002Document report = iso.statusQuery(pacs028());

        assertThat(status(report).status()).isEqualTo("PDNG");
        assertThat(report.statusReport().originalGroup().originalMessageId()).isEqualTo("STS-1");
        assertThat(report.statusReport().originalGroup().originalMessageName()).isEqualTo("pacs.028.001.03");
    }

    @Test
    void aStatusRequestForATransferTheBankNeverSawIsRejectedWithTwentyFive() {
        when(nip.statusQuery(SESSION)).thenReturn(new TransferResponse(SESSION, "25", "Unable to locate record"));

        TransactionStatus status = status(iso.statusQuery(pacs028()));

        assertThat(status.status()).isEqualTo("RJCT");
        assertThat(status.reason().reason().proprietary()).isEqualTo("25");
    }

    private static Pacs028Document pacs028() {
        return XmlMapper.builder().build().readValue(IsoXml.pacs028(SESSION), Pacs028Document.class);
    }

    private void knownAccount() {
        when(nip.nameEnquiry(any())).thenReturn(
                new NameEnquiryResponse(ENQUIRY, "999001", "0123456789", "TUNDE BAKARE", "00"));
    }

    private static TransactionStatus status(Pacs002Document report) {
        return report.statusReport().transactionStatus();
    }

    private static Pacs008Document pacs008(String currency, String amount) {
        return XmlMapper.builder().build().readValue(IsoXml.pacs008(SESSION, currency, amount, "0123456789"),
                Pacs008Document.class);
    }
}
