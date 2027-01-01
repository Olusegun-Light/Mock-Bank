package com.olusegunlight.mockbank.transferview.service;

import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import com.olusegunlight.mockbank.settlement.repository.EventStore;
import com.olusegunlight.mockbank.transferview.dto.ProjectionStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;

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
        long checkpoint = lockCheckpoint();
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

    @Transactional
    public ProjectionStatus rebuild() {
        lockCheckpoint();
        jdbc.sql("DELETE FROM transfer_view").update();
        jdbc.sql("UPDATE projection_checkpoints SET last_version = 0 WHERE name = :name").param("name", NAME).update();
        catchUp();
        return status();
    }

    @Transactional(readOnly = true)
    public ProjectionStatus status() {
        long checkpoint = jdbc.sql("SELECT last_version FROM projection_checkpoints WHERE name = :name")
                .param("name", NAME)
                .query(Long.class)
                .single();
        long latest = jdbc.sql("SELECT COALESCE(MAX(version), 0) FROM settlement_events")
                .query(Long.class)
                .single();
        return new ProjectionStatus(NAME, checkpoint, latest, latest - checkpoint);
    }

    private long lockCheckpoint() {
        return jdbc.sql("SELECT last_version FROM projection_checkpoints WHERE name = :name FOR UPDATE")
                .param("name", NAME)
                .query(Long.class)
                .single();
    }

    private void project(TransferRecorded transfer) {
        jdbc.sql("""
                        INSERT INTO transfer_view
                            (session_id, amount_minor, reported_code, actual_code, occurred_at, settles_at)
                        VALUES (:sessionId, :amountMinor, :reportedCode, :actualCode, :occurredAt, :settlesAt)
                        ON CONFLICT (session_id) DO NOTHING
                        """)
                .param("sessionId", transfer.sessionId())
                .param("amountMinor", transfer.amountMinor())
                .param("reportedCode", transfer.reported().code())
                .param("actualCode", transfer.actual().code())
                .param("occurredAt", Timestamp.from(transfer.occurredAt()))
                .param("settlesAt", Timestamp.from(transfer.settlesAt()))
                .update();
    }
}
