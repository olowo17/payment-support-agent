CREATE TABLE ledger_entries (
                                id         UUID PRIMARY KEY,
                                payment_id UUID           NOT NULL REFERENCES payments (id),
                                refund_id  UUID           REFERENCES refunds (id),
                                account    VARCHAR(20)    NOT NULL,
                                amount     NUMERIC(19, 2) NOT NULL CHECK (amount <> 0),
                                currency   VARCHAR(3)     NOT NULL,
                                created_at TIMESTAMPTZ    NOT NULL,
                                UNIQUE NULLS NOT DISTINCT (payment_id, refund_id, account)
);