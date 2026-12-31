CREATE TABLE transfer_view (
    session_id    TEXT PRIMARY KEY,
    amount_minor  BIGINT      NOT NULL,
    reported_code TEXT        NOT NULL,
    actual_code   TEXT        NOT NULL,
    occurred_at   TIMESTAMPTZ NOT NULL
);

CREATE INDEX transfer_view_reported_code_idx ON transfer_view (reported_code, occurred_at DESC);

CREATE TABLE projection_checkpoints (
    name         TEXT PRIMARY KEY,
    last_version BIGINT NOT NULL CHECK (last_version >= 0)
);

INSERT INTO projection_checkpoints (name, last_version) VALUES ('transfer-view', 0);
