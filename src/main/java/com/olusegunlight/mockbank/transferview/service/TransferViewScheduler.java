package com.olusegunlight.mockbank.transferview.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TransferViewScheduler {

    private final TransferViewProjection projection;

    public TransferViewScheduler(TransferViewProjection projection) {
        this.projection = projection;
    }

    @Scheduled(fixedDelayString = "${mockbank.projection-interval}")
    void catchUp() {
        projection.catchUp();
    }
}
