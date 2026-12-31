package com.olusegunlight.mockbank.transferview.service;

import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import com.olusegunlight.mockbank.settlement.repository.EventStore;

import java.sql.Timestamp;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferViewProjection {

    static final String NAME = "transfer-view";

    private final EventStore events;
    private final JdbcClient jdbc;

    public TransferViewProjection(EventStore events, JdbcClient jdbc) {
        this.events = events;
        this.jdbc = jdbc;
    }

    @Transactional
    public int catchUp() {
        long checkpoint = jdbc.sql("SELECT last_version FROM projection_checkpoints WHERE name = :name FOR UPDATE")
                .param("name", NAME)
                .query(Long.class)
                .single();
        List<SettlementEvent> newEvents = events.loadAfter(checkpoint);
        for (SettlementEvent event : newEvents) {
            if (event instanceof TransferRecorded transfer) {
                project(transfer);
            }
        }
        jdbc.sql("UPDATE projection_checkpoints SET last_version = :version WHERE name = :name")
                .param("version", checkpoint + newEvents.size())
                .param("name", NAME)
                .update();
        return newEvents.size();
    }

    private void project(TransferRecorded transfer) {
        jdbc.sql("""
                        INSERT INTO transfer_view (session_id, amount_minor, reported_code, actual_code, occurred_at)
                        VALUES (:sessionId, :amountMinor, :reportedCode, :actualCode, :occurredAt)
                        ON CONFLICT (session_id) DO NOTHING
                        """)
                .param("sessionId", transfer.sessionId())
                .param("amountMinor", transfer.amountMinor())
                .param("reportedCode", transfer.reported().code())
                .param("actualCode", transfer.actual().code())
                .param("occurredAt", Timestamp.from(transfer.occurredAt()))
                .update();
    }
}
