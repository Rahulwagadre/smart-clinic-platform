-- Events that wait to be sent to Kafka. They are saved together with the change they describe.
CREATE TABLE outbox_events (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id UUID NOT NULL DEFAULT gen_random_uuid(),
    topic VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    event_key UUID NOT NULL,
    clinic_id UUID NOT NULL,
    payload TEXT NOT NULL,
    request_id VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Alerts now live in the database of the notification service. Old alerts are not moved.
DROP SCHEMA notification CASCADE;
