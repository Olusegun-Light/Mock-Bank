CREATE TABLE settlement_events
(
    version       BIGINT PRIMARY KEY CHECK (version > 0),
    event_type    TEXT        NOT NULL CHECK (event_type IN ('SETTLEMENT_FUNDED', 'TRANSFER_RECORDED')),
    occurred_at   TIMESTAMPTZ NOT NULL,
    amount_minor  BIGINT      NOT NULL CHECK (amount_minor > 0),
    session_id    TEXT UNIQUE,
    reported_code TEXT,
    actual_code   TEXT,
    CHECK (event_type <> 'TRANSFER_RECORDED'
        OR (session_id IS NOT NULL AND reported_code IS NOT NULL AND actual_code IS NOT NULL))
);

CREATE FUNCTION reject_settlement_event_change() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'settlement_events is append-only';
END;
$$;

CREATE TRIGGER settlement_events_append_only
    BEFORE UPDATE OR DELETE ON settlement_events
    FOR EACH ROW EXECUTE FUNCTION reject_settlement_event_change();
