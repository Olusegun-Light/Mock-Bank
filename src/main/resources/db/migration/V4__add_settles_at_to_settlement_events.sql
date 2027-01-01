ALTER TABLE settlement_events ADD COLUMN settles_at TIMESTAMPTZ;

ALTER TABLE settlement_events ADD CONSTRAINT settlement_events_settles_after_occurring
    CHECK (settles_at IS NULL OR settles_at >= occurred_at);
