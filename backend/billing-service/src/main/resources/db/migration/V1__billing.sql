CREATE TABLE patient_refs (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    UNIQUE (id, clinic_id)
);

CREATE TABLE invoice_counters (
    clinic_id UUID PRIMARY KEY,
    last_number BIGINT NOT NULL
);

CREATE TABLE invoices (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    appointment_id UUID NOT NULL UNIQUE,
    number BIGINT NOT NULL,
    patient_id UUID NOT NULL,
    doctor_name VARCHAR(255) NOT NULL,
    visit_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    total NUMERIC(12, 2) NOT NULL CHECK (total >= 0),
    version BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    UNIQUE (id, clinic_id),
    UNIQUE (clinic_id, number),
    FOREIGN KEY (patient_id, clinic_id) REFERENCES patient_refs (id, clinic_id)
);

CREATE TABLE invoice_items (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    invoice_id UUID NOT NULL,
    position INTEGER NOT NULL,
    description VARCHAR(300) NOT NULL,
    amount NUMERIC(10, 2) NOT NULL,
    FOREIGN KEY (invoice_id, clinic_id) REFERENCES invoices (id, clinic_id)
);
CREATE INDEX idx_invoice_items_invoice ON invoice_items (invoice_id);

CREATE TABLE payments (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    -- One payment settles one invoice.
    invoice_id UUID NOT NULL UNIQUE,
    amount NUMERIC(12, 2) NOT NULL,
    method VARCHAR(20) NOT NULL,
    received_by UUID NOT NULL,
    received_at TIMESTAMPTZ NOT NULL,
    FOREIGN KEY (invoice_id, clinic_id) REFERENCES invoices (id, clinic_id)
);
CREATE INDEX idx_payments_clinic_received ON payments (clinic_id, received_at);

-- Kafka can deliver an event twice. Known event IDs are skipped.
CREATE TABLE processed_events (
    event_id UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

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
