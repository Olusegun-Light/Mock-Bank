package com.olusegunlight.mockbank.chaos;

import java.util.concurrent.atomic.AtomicReference;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

@Component
public class FaultInjector {

    private final AtomicReference<ChaosProperties> settings;
    private final RandomGenerator random;

    public FaultInjector(ChaosProperties chaos, RandomGenerator chaosRandom) {
        this.settings = new AtomicReference<>(chaos);
        this.random = chaosRandom;
    }

    public ChaosProperties current() {
        return settings.get();
    }

    public void update(ChaosProperties chaos) {
        settings.set(chaos);
    }

    public Fault next() {
        ChaosProperties chaos = settings.get();
        if (!chaos.enabled()) {
            return Fault.NONE;
        }
        double roll = random.nextDouble();
        if (roll < chaos.bankUnavailableRate()) {
            return Fault.BANK_UNAVAILABLE;
        }
        roll -= chaos.bankUnavailableRate();
        if (roll < chaos.pendingRate()) {
            return Fault.PENDING;
        }
        roll -= chaos.pendingRate();
        if (roll < chaos.timeoutRate()) {
            return Fault.TIMEOUT;
        }
        return Fault.NONE;
    }

    public boolean lateSuccess() {
        return random.nextDouble() < settings.get().lateSuccessRate();
    }

    public void delay() {
        ChaosProperties chaos = settings.get();
        if (!chaos.enabled() || chaos.maxLatency().isZero()) {
            return;
        }
        long millis = random.nextLong(chaos.maxLatency().toMillis() + 1);
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
