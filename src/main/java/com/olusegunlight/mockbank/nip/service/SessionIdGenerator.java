package com.olusegunlight.mockbank.nip.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class SessionIdGenerator {

    static final String MOCK_BANK_CODE = "999999";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyMMddHHmmss");

    private final Clock clock;

    public SessionIdGenerator(Clock clock) {
        this.clock = clock;
    }

    public String next() {
        long random = ThreadLocalRandom.current().nextLong(1_000_000_000_000L);
        return MOCK_BANK_CODE + LocalDateTime.now(clock).format(STAMP) + String.format("%012d", random);
    }
}
