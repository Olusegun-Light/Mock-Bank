CREATE TABLE settlement_snapshots (
                                      version       BIGINT      PRIMARY KEY REFERENCES settlement_events (version),
                                      balance_minor BIGINT      NOT NULL,
                                      taken_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
