package com.olusegunlight.mockbank.chaos;

import java.util.Random;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChaosConfig {

    @Bean
    RandomGenerator chaosRandom(ChaosProperties chaos) {
        return chaos.seed() == null ? new Random() : new Random(chaos.seed());
    }
}
