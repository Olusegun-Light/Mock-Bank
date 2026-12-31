package com.olusegunlight.mockbank.settlement.repository;

import com.olusegunlight.mockbank.settlement.domain.SettlementSnapshot;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcSnapshotStore implements SnapshotStore {

    private final JdbcClient jdbc;

    public JdbcSnapshotStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<SettlementSnapshot> latest() {
        return jdbc.sql("SELECT version, balance_minor FROM settlement_snapshots ORDER BY version DESC LIMIT 1")
                .query((rs, rowNum) -> new SettlementSnapshot(rs.getLong("version"), rs.getLong("balance_minor")))
                .optional();
    }

    @Override
    public void save(SettlementSnapshot snapshot) {
        jdbc.sql("""
                        INSERT INTO settlement_snapshots (version, balance_minor)
                        VALUES (:version, :balanceMinor)
                        ON CONFLICT (version) DO NOTHING
                        """)
                .param("version", snapshot.version())
                .param("balanceMinor", snapshot.balanceMinor())
                .update();
    }
}
