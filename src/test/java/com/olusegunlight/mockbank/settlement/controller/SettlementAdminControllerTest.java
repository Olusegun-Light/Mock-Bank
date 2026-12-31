package com.olusegunlight.mockbank.settlement.controller;

import com.olusegunlight.mockbank.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class SettlementAdminControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void theRealSnapshotsMatchTheRealHistory() {
        assertThat(mvc.get().uri("/api/v1/admin/settlement/verify").exchange())
                .hasStatusOk()
                .bodyJson().extractingPath("$.matches").isEqualTo(true);
    }
}
