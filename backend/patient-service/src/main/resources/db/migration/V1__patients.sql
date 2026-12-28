CREATE TABLE patients (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    date_of_birth DATE,
    gender VARCHAR(20),
    allergies VARCHAR(500),
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    UNIQUE (id, clinic_id)
);
CREATE INDEX idx_patients_clinic_name ON patients (clinic_id, name);

CREATE TABLE visits (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    appointment_id UUID NOT NULL UNIQUE,
    patient_id UUID NOT NULL,
    doctor_user_id UUID,
    doctor_name VARCHAR(255) NOT NULL,
    visit_date DATE NOT NULL,
    start_time TIME NOT NULL,
    reason VARCHAR(500),
    temperature_f NUMERIC(4, 1),
    blood_pressure VARCHAR(7),
    pulse INTEGER,
    weight_kg NUMERIC(4, 1),
    notes VARCHAR(5000),
    diagnosis VARCHAR(1000),
    status VARCHAR(20) NOT NULL,
    version BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    UNIQUE (id, clinic_id),
    FOREIGN KEY (patient_id, clinic_id) REFERENCES patients (id, clinic_id)
);
CREATE INDEX idx_visits_doctor_status ON visits (doctor_user_id, status);
CREATE INDEX idx_visits_patient ON visits (patient_id, visit_date);

CREATE TABLE prescription_items (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    visit_id UUID NOT NULL,
    position INTEGER NOT NULL,
    medicine VARCHAR(255) NOT NULL,
    dose VARCHAR(100),
    frequency VARCHAR(100),
    days INTEGER,
    instructions VARCHAR(255),
    FOREIGN KEY (visit_id, clinic_id) REFERENCES visits (id, clinic_id)
);
CREATE INDEX idx_prescription_visit ON prescription_items (visit_id);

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
