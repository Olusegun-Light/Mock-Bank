package com.olusegunlight.mockbank.chaos;

import com.olusegunlight.mockbank.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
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
class ChaosControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private FaultInjector faults;

    @AfterEach
    void switchChaosOff() {
        faults.update(ChaosProperties.disabled());
    }

    @Test
    void chaosCanBeSwitchedOnWhileTheAppRuns() {
        assertThat(faults.next()).isEqualTo(Fault.NONE);

        assertThat(put("""
                {"enabled": true, "bankUnavailableRate": 1.0, "pendingRate": 0, "timeoutRate": 0,
                 "lateSuccessRate": 0, "maxLatencyMillis": 0}
                """)).hasStatusOk();

        assertThat(faults.next()).isEqualTo(Fault.BANK_UNAVAILABLE);
    }

    @Test
    void ratesThatAddUpToMoreThanOneAreABadRequestAndChangeNothing() {
        assertThat(put("""
                {"enabled": true, "bankUnavailableRate": 0.6, "pendingRate": 0.6, "timeoutRate": 0,
                 "lateSuccessRate": 0, "maxLatencyMillis": 0}
                """)).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(faults.current().enabled()).isFalse();
    }

    @Test
    void aRateAboveOneIsABadRequest() {
        assertThat(put("""
                {"enabled": true, "bankUnavailableRate": 1.5, "pendingRate": 0, "timeoutRate": 0,
                 "lateSuccessRate": 0, "maxLatencyMillis": 0}
                """)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    private MvcTestResult put(String json) {
        return mvc.put().uri("/api/v1/chaos").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }
}
