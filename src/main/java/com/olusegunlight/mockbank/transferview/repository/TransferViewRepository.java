package com.olusegunlight.mockbank.transferview.repository;

import com.olusegunlight.mockbank.transferview.dto.TransferView;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class TransferViewRepository {

    private final JdbcClient jdbc;

    public TransferViewRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<TransferView> search(String reportedCode, boolean reportedDifferentlyOnly, int limit) {
        return jdbc.sql("""
                        SELECT session_id, amount_minor, reported_code, actual_code, occurred_at
                        FROM transfer_view
                        WHERE (CAST(:reportedCode AS TEXT) IS NULL OR reported_code = :reportedCode)
                          AND (:reportedDifferentlyOnly = FALSE OR reported_code <> actual_code)
                        ORDER BY occurred_at DESC, session_id
                        LIMIT :limit
                        """)
                .param("reportedCode", reportedCode)
                .param("reportedDifferentlyOnly", reportedDifferentlyOnly)
                .param("limit", limit)
                .query((rs, rowNum) -> new TransferView(rs.getString("session_id"), rs.getLong("amount_minor"),
                        rs.getString("reported_code"), rs.getString("actual_code"),
                        rs.getTimestamp("occurred_at").toInstant()))
                .list();
    }
}
