-- Patients and visits now live in the database of the patient service. They travel there through Kafka.
-- The demo clinics are left out, because they are filled again at every start.
INSERT INTO outbox_events (topic, event_type, event_key, clinic_id, payload)
SELECT 'patient.import', 'PatientImported', clinic_id, clinic_id, json_build_object(
           'id', id, 'name', name, 'phone', phone, 'dateOfBirth', date_of_birth, 'gender', gender,
           'allergies', allergies, 'createdBy', created_by, 'createdAt', created_at)
FROM patient.patients
WHERE clinic_id NOT IN (SELECT clinic_id FROM identity.users WHERE demo)
ORDER BY created_at;

INSERT INTO outbox_events (topic, event_type, event_key, clinic_id, payload)
SELECT 'patient.import', 'VisitImported', v.clinic_id, v.clinic_id, json_build_object(
           'id', v.id, 'appointmentId', v.appointment_id, 'patientId', v.patient_id, 'doctorUserId', v.doctor_user_id,
           'doctorName', v.doctor_name, 'date', v.visit_date, 'startTime', v.start_time, 'reason', v.reason,
           'temperatureF', v.temperature_f, 'bloodPressure', v.blood_pressure, 'pulse', v.pulse, 'weightKg', v.weight_kg,
           'notes', v.notes, 'diagnosis', v.diagnosis, 'status', v.status, 'createdAt', v.created_at,
           'prescription', (SELECT coalesce(json_agg(json_build_object(
                                'medicine', i.medicine, 'dose', i.dose, 'frequency', i.frequency, 'days', i.days,
                                'instructions', i.instructions) ORDER BY i.position), '[]')
                            FROM patient.prescription_items i WHERE i.visit_id = v.id))
FROM patient.visits v
WHERE v.clinic_id NOT IN (SELECT clinic_id FROM identity.users WHERE demo)
ORDER BY v.created_at;

DROP SCHEMA patient CASCADE;

-- Kafka can deliver an event twice. Known event IDs are skipped.
CREATE TABLE processed_events (
    event_id UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
