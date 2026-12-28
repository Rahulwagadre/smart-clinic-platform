-- Deletes and refills the logins of the two demo clinics. The scheduling service fills the rest of the demo and
-- uses the same IDs and doctor names.
CREATE OR REPLACE FUNCTION pg_temp.demo_id(key TEXT) RETURNS UUID LANGUAGE sql IMMUTABLE AS
    $$ SELECT md5('smart-clinic-demo-' || key)::uuid $$;

DELETE FROM identity.refresh_tokens WHERE user_id IN (
    SELECT id FROM identity.users WHERE clinic_id IN (pg_temp.demo_id('clinic-1'), pg_temp.demo_id('clinic-2')));
DELETE FROM identity.users WHERE clinic_id IN (pg_temp.demo_id('clinic-1'), pg_temp.demo_id('clinic-2'));
DELETE FROM identity.clinics WHERE id IN (pg_temp.demo_id('clinic-1'), pg_temp.demo_id('clinic-2'));

INSERT INTO identity.clinics (id, name, email, phone, created_at)
VALUES (pg_temp.demo_id('clinic-1'), 'Sunrise Family Clinic', 'demo1@smart-clinic.example', '0000000000', now()),
       (pg_temp.demo_id('clinic-2'), 'Lakeside Dental Care', 'demo2@smart-clinic.example', '0000000000', now());

-- '!' is not a password hash, so no password can ever match.
INSERT INTO identity.users (id, clinic_id, name, email, password, role, active, must_change_password, demo, created_at)
SELECT pg_temp.demo_id(person.key || '-' || person.clinic || person.suffix), pg_temp.demo_id('clinic-' || person.clinic),
       person.name, 'demo-' || person.key || person.clinic || person.suffix || '@smart-clinic.example', '!', person.role,
       TRUE, FALSE, person.demo, now()
FROM (VALUES ('admin', 1, '', 'Asha Verma', 'CLINIC_ADMIN', TRUE),
             ('desk', 1, '', 'Kiran Patil', 'RECEPTIONIST', TRUE),
             ('doctor-user', 1, '-1', 'Dr Meera Rao', 'DOCTOR', TRUE),
             ('doctor-user', 1, '-2', 'Dr Sameer Khan', 'DOCTOR', FALSE),
             ('admin', 2, '', 'Asha Verma', 'CLINIC_ADMIN', TRUE),
             ('desk', 2, '', 'Kiran Patil', 'RECEPTIONIST', TRUE),
             ('doctor-user', 2, '-1', 'Dr Nikhil Shetty', 'DOCTOR', TRUE),
             ('doctor-user', 2, '-2', 'Dr Priya Menon', 'DOCTOR', FALSE))
    AS person (key, clinic, suffix, name, role, demo);
