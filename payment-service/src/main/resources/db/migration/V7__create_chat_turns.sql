CREATE TABLE chat_turns (
    id              UUID PRIMARY KEY,
    conversation_id UUID          NOT NULL,
    customer_id     VARCHAR(64)   NOT NULL,
    question        VARCHAR(2000) NOT NULL,
    answer          TEXT          NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL
);

CREATE INDEX chat_turns_conversation_id_idx ON chat_turns (conversation_id);
