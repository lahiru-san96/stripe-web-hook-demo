CREATE TABLE orders (
    reference         TEXT PRIMARY KEY,
    payment_intent_id TEXT        NOT NULL UNIQUE,
    expected_minor    BIGINT      NOT NULL CHECK (expected_minor > 0),
    currency          CHAR(3)     NOT NULL,
    paid_minor        BIGINT      NOT NULL DEFAULT 0 CHECK (paid_minor >= 0),
    refunded_minor    BIGINT      NOT NULL DEFAULT 0 CHECK (refunded_minor >= 0),
    failed            BOOLEAN     NOT NULL DEFAULT FALSE,
    currency_mismatch BOOLEAN     NOT NULL DEFAULT FALSE,
    status            TEXT        NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- The primary key is what stops an event being processed twice.
-- The payload is not stored, because it can contain customer details.
CREATE TABLE webhook_events (
    event_id          TEXT PRIMARY KEY,
    type              TEXT        NOT NULL,
    stripe_created_at TIMESTAMPTZ NOT NULL,
    payment_intent_id TEXT,
    outcome           TEXT,
    received_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX webhook_events_payment_intent_idx ON webhook_events (payment_intent_id);
