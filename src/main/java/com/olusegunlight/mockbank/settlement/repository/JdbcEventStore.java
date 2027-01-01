package com.olusegunlight.mockbank.settlement.repository;

import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.settlement.event.SettlementEvent;
import com.olusegunlight.mockbank.settlement.event.SettlementFunded;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcEventStore implements EventStore {

    private final JdbcClient jdbc;

    public JdbcEventStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SettlementEvent> loadAfter(long version) {
        return jdbc.sql("SELECT * FROM settlement_events WHERE version > :version ORDER BY version")
                .param("version", version)
                .query((rs, rowNum) -> toEvent(rs))
                .list();
    }

    @Override
    public Optional<TransferRecorded> findTransfer(String sessionId) {
        return jdbc.sql("SELECT * FROM settlement_events WHERE session_id = :sessionId")
                .param("sessionId", sessionId)
                .query((rs, rowNum) -> (TransferRecorded) toEvent(rs))
                .optional();
    }

    @Override
    public void append(long expectedVersion, SettlementEvent event) {
        try {
            insert(expectedVersion + 1, event);
        } catch (DuplicateKeyException e) {
            throw new ConcurrentAppendException(expectedVersion, e);
        }
    }

    private void insert(long version, SettlementEvent event) {
        switch (event) {
            case SettlementFunded funded -> jdbc.sql("""
                            INSERT INTO settlement_events (version, event_type, occurred_at, amount_minor)
                            VALUES (:version, 'SETTLEMENT_FUNDED', :occurredAt, :amountMinor)
                            """)
                    .param("version", version)
                    .param("occurredAt", Timestamp.from(funded.occurredAt()))
                    .param("amountMinor", funded.amountMinor())
                    .update();
            case TransferRecorded transfer -> jdbc.sql("""
                            INSERT INTO settlement_events
                                (version, event_type, occurred_at, amount_minor, session_id, reported_code, actual_code,
                                 settles_at)
                            VALUES (:version, 'TRANSFER_RECORDED', :occurredAt, :amountMinor, :sessionId,
                                    :reported, :actual, :settlesAt)
                            """)
                    .param("version", version)
                    .param("occurredAt", Timestamp.from(transfer.occurredAt()))
                    .param("amountMinor", transfer.amountMinor())
                    .param("sessionId", transfer.sessionId())
                    .param("reported", transfer.reported().code())
                    .param("actual", transfer.actual().code())
                    .param("settlesAt", Timestamp.from(transfer.settlesAt()))
                    .update();
        }
    }

    private static SettlementEvent toEvent(ResultSet rs) throws SQLException {
        String type = rs.getString("event_type");
        return switch (type) {
            case "SETTLEMENT_FUNDED" -> new SettlementFunded(rs.getLong("amount_minor"),
                    rs.getTimestamp("occurred_at").toInstant());
            case "TRANSFER_RECORDED" -> new TransferRecorded(rs.getString("session_id"), rs.getLong("amount_minor"),
                    code(rs.getString("reported_code")), code(rs.getString("actual_code")),
                    rs.getTimestamp("occurred_at").toInstant(), toInstant(rs.getTimestamp("settles_at")));
            default -> throw new IllegalStateException("Unknown event type " + type);
        };
    }

    private static NipResponseCode code(String code) {
        return NipResponseCode.fromCode(code)
                .orElseThrow(() -> new IllegalStateException("Unknown response code " + code));
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
