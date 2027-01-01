package com.olusegunlight.mockbank.transferview.controller;

import com.olusegunlight.mockbank.TestcontainersConfiguration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class TransferViewControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void transfersCanBeListedByTheCodeTheClientWasGiven() {
        assertThat(mvc.get().uri("/api/v1/transfers?reportedCode=97&reportedDifferentlyOnly=true").exchange())
                .hasStatusOk()
                .bodyJson().extractingPath("$").isInstanceOf(List.class);
    }

    @Test
    void aMalformedCodeOrAnOversizedPageIsRejected() {
        assertThat(mvc.get().uri("/api/v1/transfers?reportedCode=9").exchange())
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/v1/transfers?limit=500").exchange())
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theProjectionStatusAndRebuildAreAvailableToOperations() {
        assertThat(mvc.get().uri("/api/v1/admin/projections/transfer-view").exchange())
                .hasStatusOk()
                .bodyJson().extractingPath("$.name").isEqualTo("transfer-view");
        assertThat(mvc.post().uri("/api/v1/admin/projections/transfer-view/rebuild").exchange())
                .hasStatusOk()
                .bodyJson().extractingPath("$.lag").isEqualTo(0);
    }

    @Test
    void transfersStillProcessingCanBeListed() {
        assertThat(mvc.get().uri("/api/v1/transfers?processingOnly=true").exchange())
                .hasStatusOk()
                .bodyJson().extractingPath("$").isInstanceOf(List.class);
    }
}
