package com.olusegunlight.mockbank.nip.controller;

import com.jayway.jsonpath.JsonPath;
import com.olusegunlight.mockbank.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class NipControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void aNameEnquiryThenATransferIsApproved() throws Exception {
        MvcTestResult enquiry = post("/api/v1/nip/name-enquiry", """
                {"destinationBankCode": "999002", "accountNumber": "0345678912"}
                """);
        assertThat(enquiry).hasStatusOk().bodyJson().extractingPath("$.accountName").isEqualTo("BOLA ADEYEMI");
        String ref = JsonPath.read(enquiry.getResponse().getContentAsString(), "$.sessionId");

        MvcTestResult transfer = post("/api/v1/nip/transfers", """
                {"sessionId": "%s", "nameEnquiryRef": "%s", "amount": 1500.50, "narration": "Rent"}
                """.formatted("7".repeat(30), ref));

        assertThat(transfer).hasStatusOk().bodyJson().extractingPath("$.responseCode").isEqualTo("00");
    }

    @Test
    void aMalformedAccountNumberIsABadRequestNotAResponseCode() {
        MvcTestResult result = post("/api/v1/nip/name-enquiry", """
                {"destinationBankCode": "999001", "accountNumber": "12345"}
                """);

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void anAmountWithThreeDecimalPlacesIsRejected() {
        MvcTestResult result = post("/api/v1/nip/transfers", """
                {"sessionId": "%s", "nameEnquiryRef": "%s", "amount": 10.005}
                """.formatted("8".repeat(30), "8".repeat(30)));

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theSettlementBalanceCanBeAskedForAnEarlierMoment() {
        MvcTestResult result = mvc.get().uri("/api/v1/nip/settlement-balance?at=2000-01-01T00:00:00Z").exchange();

        assertThat(result).hasStatusOk().bodyJson().extractingPath("$.balanceMinor").isEqualTo(0);
    }

    @Test
    void aStatusQueryForAnUnknownSessionAnswersTwentyFive() {
        MvcTestResult result = post("/api/v1/nip/tsq", """
                {"sessionId": "%s"}
                """.formatted("6".repeat(30)));

        assertThat(result).hasStatusOk().bodyJson().extractingPath("$.responseCode").isEqualTo("25");
    }

    @Test
    void aStatusQueryWithAMalformedSessionIdIsABadRequest() {
        assertThat(post("/api/v1/nip/tsq", """
                {"sessionId": "123"}
                """)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult post(String uri, String json) {
        return mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }
}
