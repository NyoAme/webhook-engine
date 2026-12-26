CREATE TABLE events (
    event_id UUID PRIMARY KEY,
    tenant_id TEXT NOT NULL,
    event_type TEXT NOT NULL,
    payload JSONB NOT NULL,
    status TEXT NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT events_status_check CHECK (
        status IN ('PENDING', 'QUEUED', 'DELIVERING', 'RETRY_WAIT', 'DELIVERED', 'DLQ', 'REPLAYING')
    )
);

CREATE INDEX events_tenant_created_at_idx
    ON events (tenant_id, created_at DESC);
