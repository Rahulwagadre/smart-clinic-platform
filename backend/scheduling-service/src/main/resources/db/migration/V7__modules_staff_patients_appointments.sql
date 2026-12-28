-- Each module owns one schema. Modules do not reference each other's tables,
-- so a module can later move to its own database.
CREATE SCHEMA identity;
CREATE SCHEMA scheduling;
CREATE SCHEMA patient;

-- Identity
ALTER TABLE doctors DROP CONSTRAINT fk_doctor_clinic;
ALTER TABLE clinic_configurations DROP CONSTRAINT fk_clinic_config;
ALTER TABLE clinics SET SCHEMA identity;
ALTER TABLE users SET SCHEMA identity;
ALTER TABLE identity.users ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE identity.users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
CREATE INDEX idx_users_clinic ON identity.users (clinic_id);

CREATE TABLE identity.refresh_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES identity.users (id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_refresh_tokens_user ON identity.refresh_tokens (user_id);

-- Scheduling: settings. Working hours now live only on each doctor.
ALTER TABLE clinic_configurations RENAME TO clinic_settings;
ALTER TABLE clinic_settings SET SCHEMA scheduling;
ALTER TABLE scheduling.clinic_settings
    DROP COLUMN max_patients_per_day,
    DROP COLUMN start_time,
    DROP COLUMN end_time,
    DROP COLUMN working_days,
    ADD COLUMN timezone VARCHAR(50) NOT NULL DEFAULT 'Asia/Kolkata';

-- Scheduling: doctors. Email now belongs to the doctor's login in identity.
ALTER TABLE doctors SET SCHEMA scheduling;
UPDATE scheduling.doctors SET active = TRUE WHERE active IS NULL;
ALTER TABLE scheduling.doctors
    DROP COLUMN email,
    DROP COLUMN phone,
    ALTER COLUMN active SET NOT NULL,
    ADD COLUMN user_id UUID UNIQUE,
    ADD COLUMN consultation_fee NUMERIC(10, 2) NOT NULL DEFAULT 0;
ALTER TABLE doctor_availability SET SCHEMA scheduling;

CREATE TABLE scheduling.doctor_leaves (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    doctor_id UUID NOT NULL,
    from_date DATE NOT NULL,
    to_date DATE NOT NULL,
    CHECK (from_date <= to_date),
    FOREIGN KEY (doctor_id, clinic_id) REFERENCES scheduling.doctors (id, clinic_id)
);
CREATE INDEX idx_leaves_doctor ON scheduling.doctor_leaves (doctor_id, from_date);

-- Scheduling: slots
ALTER TABLE appointment_slots SET SCHEMA scheduling;
ALTER TABLE scheduling.appointment_slots ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'OPEN';
UPDATE scheduling.appointment_slots SET status = 'BOOKED' WHERE booked;
ALTER TABLE scheduling.appointment_slots DROP COLUMN booked;
ALTER TABLE scheduling.appointment_slots ADD CONSTRAINT uq_slots_id_clinic UNIQUE (id, clinic_id);
CREATE INDEX idx_slots_clinic_date ON scheduling.appointment_slots (clinic_id, slot_date);

-- Scheduling: appointments
CREATE TABLE scheduling.patient_refs (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    UNIQUE (id, clinic_id)
);

CREATE TABLE scheduling.appointments (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    -- One slot can carry one appointment. Cancelled appointments have no slot.
    slot_id UUID UNIQUE,
    doctor_id UUID NOT NULL,
    patient_id UUID NOT NULL,
    appointment_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    status VARCHAR(20) NOT NULL,
    reason VARCHAR(500),
    consultation_fee NUMERIC(10, 2) NOT NULL,
    version BIGINT NOT NULL,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CHECK ((status = 'CANCELLED') = (slot_id IS NULL)),
    FOREIGN KEY (slot_id, clinic_id) REFERENCES scheduling.appointment_slots (id, clinic_id),
    FOREIGN KEY (doctor_id, clinic_id) REFERENCES scheduling.doctors (id, clinic_id),
    FOREIGN KEY (patient_id, clinic_id) REFERENCES scheduling.patient_refs (id, clinic_id)
);
CREATE INDEX idx_appointments_clinic_date ON scheduling.appointments (clinic_id, appointment_date);
CREATE INDEX idx_appointments_doctor_date ON scheduling.appointments (doctor_id, appointment_date);

-- Patient
CREATE TABLE patient.patients (
    id UUID PRIMARY KEY,
    clinic_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    date_of_birth DATE,
    gender VARCHAR(20),
    allergies VARCHAR(500),
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_patients_clinic_name ON patient.patients (clinic_id, name);
