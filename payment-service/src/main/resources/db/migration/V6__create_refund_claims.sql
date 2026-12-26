CREATE TABLE refund_claims (
    id         UUID PRIMARY KEY,
    payment_id UUID           NOT NULL REFERENCES payments (id),
    amount     NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    reason     VARCHAR(500)   NOT NULL,
    status     VARCHAR(20)    NOT NULL,
    decided_by VARCHAR(64),
    decided_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ    NOT NULL
);

CREATE INDEX refund_claims_payment_id_idx ON refund_claims (payment_id);
