CREATE TABLE chat_usage (
    customer_id VARCHAR(64) NOT NULL,
    hour        TIMESTAMPTZ NOT NULL,
    messages    INTEGER     NOT NULL,
    PRIMARY KEY (customer_id, hour)
);
