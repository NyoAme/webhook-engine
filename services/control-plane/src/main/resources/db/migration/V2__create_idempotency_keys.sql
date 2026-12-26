CREATE TABLE idempotency_keys (
    tenant_id TEXT NOT NULL,
    idempotency_key TEXT NOT NULL,
    request_hash CHAR(64) NOT NULL,
    event_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT idempotency_keys_pkey PRIMARY KEY (tenant_id, idempotency_key),
    CONSTRAINT idempotency_keys_event_fkey FOREIGN KEY (event_id)
        REFERENCES events (event_id),
    CONSTRAINT idempotency_keys_request_hash_check CHECK (
        request_hash ~ '^[0-9a-f]{64}$'
    )
);

CREATE UNIQUE INDEX idempotency_keys_event_id_idx
    ON idempotency_keys (event_id);
