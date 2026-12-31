package com.olusegunlight.mockbank.chaos;

import com.olusegunlight.mockbank.support.ScriptedRandom;
import java.time.Duration;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FaultInjectorTest {

    private static final ChaosProperties TEN_PERCENT_EACH =
            new ChaosProperties(true, null, 0.10, 0.10, 0.10, 0.50, Duration.ZERO);

    @Test
    void eachRollLandsInItsBand() {
        FaultInjector faults = new FaultInjector(TEN_PERCENT_EACH, new ScriptedRandom(0.05, 0.15, 0.25, 0.95));

        assertThat(Stream.generate(faults::next).limit(4))
                .containsExactly(Fault.BANK_UNAVAILABLE, Fault.PENDING, Fault.TIMEOUT, Fault.NONE);
    }

    @Test
    void whenDisabledTheRandomGeneratorIsNeverAsked() {
        FaultInjector faults = new FaultInjector(ChaosProperties.disabled(), new ScriptedRandom());

        assertThat(faults.next()).isEqualTo(Fault.NONE);
    }

    @Test
    void theSameSeedGivesTheSameFaultsEveryTime() {
        FaultInjector first = new FaultInjector(TEN_PERCENT_EACH, new Random(42));
        FaultInjector second = new FaultInjector(TEN_PERCENT_EACH, new Random(42));

        List<Fault> firstRun = Stream.generate(first::next).limit(1_000).toList();
        List<Fault> secondRun = Stream.generate(second::next).limit(1_000).toList();

        assertThat(firstRun).isEqualTo(secondRun).contains(Fault.values());
    }

    @Test
    void ratesThatAddUpToMoreThanOneAreRejected() {
        assertThatThrownBy(() -> new ChaosProperties(true, null, 0.5, 0.4, 0.2, 0, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("add up to 1 or less");
    }

    @Test
    void ratesThatAddUpToExactlyOneAreAcceptedDespiteRounding() {
        assertThat(0.34 + 0.56 + 0.1).isGreaterThan(1.0);

        new ChaosProperties(true, null, 0.34, 0.56, 0.1, 0, Duration.ZERO);
    }
}
