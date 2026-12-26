CREATE TABLE outbox_events (
    event_id UUID PRIMARY KEY,
    tenant_id TEXT NOT NULL,
    payload JSONB NOT NULL,
    status TEXT NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ,
    published_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT outbox_events_event_fkey FOREIGN KEY (event_id)
        REFERENCES events (event_id),
    CONSTRAINT outbox_events_status_check CHECK (
        status IN ('PENDING', 'QUEUED', 'DELIVERING', 'RETRY_WAIT', 'DELIVERED', 'DLQ', 'REPLAYING')
    ),
    CONSTRAINT outbox_events_attempt_count_check CHECK (attempt_count >= 0)
);

CREATE INDEX outbox_events_status_created_at_idx
    ON outbox_events (status, created_at);

CREATE INDEX outbox_events_status_next_attempt_at_idx
    ON outbox_events (status, next_attempt_at);
