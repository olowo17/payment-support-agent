CREATE TABLE payments(
    id UUID PRIMARY KEY,
    customer_id VARCHAR(64) NOT NULL,
    amount NUMERIC(19,2)  NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
)