-- One email is one account across the whole platform.
UPDATE users SET email = lower(trim(email));
CREATE UNIQUE INDEX uq_users_email ON users (email);

-- Lets child tables prove that a doctor belongs to the same clinic as the row.
ALTER TABLE doctors ADD CONSTRAINT uq_doctors_id_clinic UNIQUE (id, clinic_id);
CREATE INDEX idx_doctors_clinic ON doctors (clinic_id);

-- Doctor availability gets a clinic.
ALTER TABLE doctor_availability ADD COLUMN clinic_id UUID;
UPDATE doctor_availability a SET clinic_id = d.clinic_id FROM doctors d WHERE d.id = a.doctor_id;
ALTER TABLE doctor_availability ALTER COLUMN clinic_id SET NOT NULL;
ALTER TABLE doctor_availability DROP CONSTRAINT fk_availability_doctor;
ALTER TABLE doctor_availability ADD CONSTRAINT fk_availability_doctor
    FOREIGN KEY (doctor_id, clinic_id) REFERENCES doctors (id, clinic_id);
ALTER TABLE doctor_availability ADD CONSTRAINT uq_availability_doctor_day UNIQUE (doctor_id, day_of_week);

-- Slots get a clinic, and duplicates made by generating the same day twice are removed.
-- A booked copy is kept in preference to an open one.
DELETE FROM appointment_slots s USING (
    SELECT id, row_number() OVER (
        PARTITION BY doctor_id, slot_date, start_time ORDER BY booked DESC NULLS LAST, created_at, id) AS n
    FROM appointment_slots
) ranked
WHERE s.id = ranked.id AND ranked.n > 1;

ALTER TABLE appointment_slots ADD COLUMN clinic_id UUID;
UPDATE appointment_slots s SET clinic_id = d.clinic_id FROM doctors d WHERE d.id = s.doctor_id;
ALTER TABLE appointment_slots ALTER COLUMN clinic_id SET NOT NULL;
ALTER TABLE appointment_slots DROP CONSTRAINT fk_slot_doctor;
ALTER TABLE appointment_slots ADD CONSTRAINT fk_slot_doctor
    FOREIGN KEY (doctor_id, clinic_id) REFERENCES doctors (id, clinic_id);
ALTER TABLE appointment_slots ADD CONSTRAINT uq_slot_doctor_date_start UNIQUE (doctor_id, slot_date, start_time);
