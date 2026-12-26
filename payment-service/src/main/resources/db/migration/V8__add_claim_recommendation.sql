ALTER TABLE refund_claims
    ADD COLUMN recommendation        VARCHAR(20),
    ADD COLUMN recommendation_reason TEXT;
