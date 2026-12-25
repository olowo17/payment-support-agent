CREATE TABLE refunds (
                         id              UUID PRIMARY KEY,
                         payment_id      UUID           NOT NULL REFERENCES payments (id),
                         idempotency_key VARCHAR(255)   NOT NULL UNIQUE,
                         amount          NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
                         created_at      TIMESTAMPTZ    NOT NULL
);

CREATE INDEX refunds_payment_id_idx ON refunds(payment_id);