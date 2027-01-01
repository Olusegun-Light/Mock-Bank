package com.olusegunlight.mockbank.iso.controller;

import com.olusegunlight.mockbank.TestcontainersConfiguration;
import com.olusegunlight.mockbank.iso.dto.Pacs002Document;
import com.olusegunlight.mockbank.iso.dto.Pacs002Document.TransactionStatus;
import com.olusegunlight.mockbank.support.IsoXml;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.dataformat.xml.XmlMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class IsoControllerTest {

    private static final AtomicLong SESSIONS = new AtomicLong(System.currentTimeMillis() * 1_000 + 700_000_000);
    private static final XmlMapper XML = XmlMapper.builder().build();

    @Autowired
    private MockMvcTester mvc;

    @Test
    void aPacs008IsCreditedAndAnsweredWithASettledPacs002() throws Exception {
        String session = nextSession();

        MvcTestResult result = post(IsoXml.pacs008(session, "NGN", "1500.50", "0123456789"));

        assertThat(result).hasStatusOk().hasContentTypeCompatibleWith(MediaType.APPLICATION_XML);
        String body = result.getResponse().getContentAsString();
        assertThat(body).startsWith("<Document xmlns=\"" + Pacs002Document.NAMESPACE + "\">");
        assertThat(status(body)).isEqualTo(new TransactionStatus(session, "ACSC", null));
    }

    @Test
    void anUnknownAccountIsRejectedWithItsNipCode() throws Exception {
        MvcTestResult result = post(IsoXml.pacs008(nextSession(), "NGN", "10.00", "9999999999"));

        TransactionStatus status = status(result.getResponse().getContentAsString());
        assertThat(status.status()).isEqualTo("RJCT");
        assertThat(status.reason().reason().proprietary()).isEqualTo("07");
    }

    @Test
    void aMessageThatBreaksTheSchemaRulesIsABadRequest() {
        assertThat(post(IsoXml.pacs008("123", "NGN", "10.00", "0123456789"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post(IsoXml.pacs008(nextSession(), "NGN", "10.005", "0123456789")))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void externalEntitiesAreNeverResolved() {
        String xxe = """
                <?xml version="1.0"?>
                <!DOCTYPE Document [<!ENTITY secret SYSTEM "file:///etc/hosts">]>
                <Document><FIToFICstmrCdtTrf><GrpHdr><MsgId>&secret;</MsgId></GrpHdr></FIToFICstmrCdtTrf></Document>
                """;

        assertThat(post(xxe)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aBrowserAskingTheJsonApiStillGetsJson() {
        MvcTestResult result = mvc.get().uri("/api/v1/nip/settlement-balance")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .exchange();

        assertThat(result).hasStatusOk().hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    }

    @Test
    void aStatusRequestAfterACreditReportsItSettled() throws Exception {
        String session = nextSession();
        post(IsoXml.pacs008(session, "NGN", "25.00", "0123456789"));

        MvcTestResult result = mvc.post().uri("/api/v1/iso/pacs028").contentType(MediaType.APPLICATION_XML)
                .content(IsoXml.pacs028(session)).exchange();

        assertThat(result).hasStatusOk();
        assertThat(status(result.getResponse().getContentAsString()))
                .isEqualTo(new TransactionStatus(session, "ACSC", null));
    }

    private MvcTestResult post(String xml) {
        return mvc.post().uri("/api/v1/iso/pacs008").contentType(MediaType.APPLICATION_XML).content(xml).exchange();
    }

    private static TransactionStatus status(String xml) {
        return XML.readValue(xml, Pacs002Document.class).statusReport().transactionStatus();
    }

    private static String nextSession() {
        return String.valueOf(SESSIONS.incrementAndGet()) + "0".repeat(30 - 16);
    }
}
