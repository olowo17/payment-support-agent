CREATE TABLE payment_events (
                                id         UUID PRIMARY KEY,
                                payment_id UUID         NOT NULL REFERENCES payments (id),
                                type       VARCHAR(30)  NOT NULL,
                                detail     VARCHAR(255) NOT NULL,
                                created_at TIMESTAMPTZ  NOT NULL
);

CREATE INDEX payment_events_payment_id_idx ON payment_events (payment_id);