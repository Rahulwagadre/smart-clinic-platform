CREATE SCHEMA billing;
CREATE SCHEMA notification;

-- Patient: visits
ALTER TABLE patient.patients ADD CONSTRAINT uq_patients_id_clinic UNIQUE (id, clinic_id);

CREATE TABLE patient.visits (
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
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    UNIQUE (id, clinic_id),
    FOREIGN KEY (patient_id, clinic_id) REFERENCES patient.patients (id, clinic_id)
);
CREATE INDEX idx_visits_doctor_status ON patient.visits (doctor_user_id, status);
CREATE INDEX idx_visits_patient ON patient.visits (patient_id, visit_date);

CREATE TABLE patient.prescription_items (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    visit_id UUID NOT NULL,
    position INTEGER NOT NULL,
    medicine VARCHAR(255) NOT NULL,
    dose VARCHAR(100),
    frequency VARCHAR(100),
    days INTEGER,
    instructions VARCHAR(255),
    FOREIGN KEY (visit_id, clinic_id) REFERENCES patient.visits (id, clinic_id)
);
CREATE INDEX idx_prescription_visit ON patient.prescription_items (visit_id);

-- Patients who are already checked in need a visit too. Only this one-time step reads across modules.
INSERT INTO patient.visits (id, clinic_id, appointment_id, patient_id, doctor_user_id, doctor_name, visit_date,
                            start_time, reason, status, version, created_by, created_at, updated_at)
SELECT gen_random_uuid(), a.clinic_id, a.id, a.patient_id, d.user_id, d.name, a.appointment_date,
       a.start_time, a.reason, 'OPEN', 0, a.created_by, now(), now()
FROM scheduling.appointments a
JOIN scheduling.doctors d ON d.id = a.doctor_id
WHERE a.status = 'CHECKED_IN';

-- Billing
CREATE TABLE billing.patient_refs (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    UNIQUE (id, clinic_id)
);
INSERT INTO billing.patient_refs (id, clinic_id, name, phone) SELECT id, clinic_id, name, phone FROM patient.patients;

CREATE TABLE billing.invoice_counters (
    clinic_id UUID PRIMARY KEY,
    last_number BIGINT NOT NULL
);

CREATE TABLE billing.invoices (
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
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    UNIQUE (id, clinic_id),
    UNIQUE (clinic_id, number),
    FOREIGN KEY (patient_id, clinic_id) REFERENCES billing.patient_refs (id, clinic_id)
);

CREATE TABLE billing.invoice_items (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    invoice_id UUID NOT NULL,
    position INTEGER NOT NULL,
    description VARCHAR(300) NOT NULL,
    amount NUMERIC(10, 2) NOT NULL,
    FOREIGN KEY (invoice_id, clinic_id) REFERENCES billing.invoices (id, clinic_id)
);
CREATE INDEX idx_invoice_items_invoice ON billing.invoice_items (invoice_id);

CREATE TABLE billing.payments (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    -- One payment settles one invoice.
    invoice_id UUID NOT NULL UNIQUE,
    amount NUMERIC(12, 2) NOT NULL,
    method VARCHAR(20) NOT NULL,
    received_by UUID NOT NULL,
    received_at TIMESTAMPTZ NOT NULL,
    FOREIGN KEY (invoice_id, clinic_id) REFERENCES billing.invoices (id, clinic_id)
);
CREATE INDEX idx_payments_clinic_received ON billing.payments (clinic_id, received_at);

-- Notification
CREATE TABLE notification.notifications (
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
CREATE INDEX idx_notifications_clinic_created ON notification.notifications (clinic_id, created_at);
