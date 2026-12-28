CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    user_id UUID,
    role VARCHAR(20),
    text VARCHAR(500) NOT NULL,
    link VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    read_at TIMESTAMPTZ,
    CHECK ((user_id IS NULL) <> (role IS NULL))
);
CREATE INDEX idx_notifications_clinic_created ON notifications (clinic_id, created_at);

-- Kafka can deliver an event twice. Known event IDs are skipped.
CREATE TABLE processed_events (
    event_id UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
