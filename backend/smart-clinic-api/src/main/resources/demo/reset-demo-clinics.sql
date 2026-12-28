-- Deletes and refills the two demo clinics. All people are made up. Dates are relative to today in India.
CREATE OR REPLACE FUNCTION pg_temp.demo_id(key TEXT) RETURNS UUID LANGUAGE sql IMMUTABLE AS
    $$ SELECT md5('smart-clinic-demo-' || key)::uuid $$;

DO
$$
DECLARE
    demo_clinics UUID[] := ARRAY[pg_temp.demo_id('clinic-1'), pg_temp.demo_id('clinic-2')];
    zone CONSTANT TEXT := 'Asia/Kolkata';
    today CONSTANT DATE := (now() AT TIME ZONE zone)::date;
    patient_names CONSTANT TEXT[] := ARRAY[
        'Aarav Mehta', 'Diya Kulkarni', 'Kabir Sinha', 'Ananya Joshi', 'Rohan Desai', 'Isha Nair',
        'Vihaan Gupta', 'Meera Pillai', 'Arjun Bhatt', 'Saanvi Reddy', 'Dev Malhotra', 'Tara Fernandes'];

    -- One row per kind of visit: reason, findings, diagnosis, medicine, dose, how often, days, instructions
    cases TEXT[][];
    doctor_names TEXT[];
    specializations TEXT[];
    fees NUMERIC[];
    clinic_names CONSTANT TEXT[] := ARRAY['Sunrise Family Clinic', 'Lakeside Dental Care'];

    c INTEGER;
    clinic UUID;
    admin_user UUID;
    desk_user UUID;
    doctor INTEGER;
    doctor_user UUID;
    doctor_ref UUID;
    days_ago INTEGER;
    visit_day DATE;
    n INTEGER;
    counter INTEGER;
    times TIME[];
    statuses TEXT[];
    kind INTEGER;
    who INTEGER;
    patient UUID;
    appt UUID;
    slot UUID;
    visit UUID;
    invoice UUID;
    starts TIME;
    moment TIMESTAMPTZ;
    invoice_number BIGINT;
    extra NUMERIC;
    paid BOOLEAN;
BEGIN
    DELETE FROM billing.payments WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM billing.invoice_items WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM billing.invoices WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM billing.invoice_counters WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM billing.patient_refs WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM patient.prescription_items WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM patient.visits WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM patient.patients WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM scheduling.appointments WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM scheduling.appointment_slots WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM scheduling.doctor_leaves WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM scheduling.doctor_availability WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM scheduling.doctors WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM scheduling.patient_refs WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM scheduling.clinic_settings WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM identity.refresh_tokens WHERE user_id IN (SELECT id FROM identity.users WHERE clinic_id = ANY (demo_clinics));
    DELETE FROM identity.users WHERE clinic_id = ANY (demo_clinics);
    DELETE FROM identity.clinics WHERE id = ANY (demo_clinics);

    FOR c IN 1..2 LOOP
        clinic := demo_clinics[c];
        admin_user := pg_temp.demo_id('admin-' || c);
        desk_user := pg_temp.demo_id('desk-' || c);
        invoice_number := 0;

        -- The notification service deletes the clinic's alerts, then creates new ones from the events below.
        -- All of them share one key, so Kafka keeps them in order.
        INSERT INTO outbox_events (topic, event_type, event_key, clinic_id, payload)
        VALUES ('demo.events', 'DemoClinicReset', clinic, clinic, '{}');

        IF c = 1 THEN
            doctor_names := ARRAY['Dr Meera Rao', 'Dr Sameer Khan'];
            specializations := ARRAY['General medicine', 'Cardiology'];
            fees := ARRAY[500, 900];
            cases := ARRAY[
                ['Fever for two days', 'Throat slightly red, chest clear', 'Viral fever', 'Paracetamol 500 mg', '1 tablet', '3 times a day', '3', 'After food'],
                ['Sneezing and itchy eyes', 'Watery eyes, no fever', 'Seasonal allergy', 'Cetirizine 10 mg', '1 tablet', 'Once a day', '7', 'At night'],
                ['Burning in the stomach', 'Mild tenderness above the navel', 'Acidity', 'Pantoprazole 40 mg', '1 tablet', 'Once a day', '14', 'Before breakfast'],
                ['Loose motions', 'Mild dehydration', 'Stomach infection', 'Rehydration salts', '1 sachet in 1 litre of water', 'Sip through the day', '2', NULL],
                ['Follow-up for blood pressure', 'Feels well, no complaints', 'High blood pressure, under control', 'Amlodipine 5 mg', '1 tablet', 'Once a day', '30', 'Same time every day']];
        ELSE
            doctor_names := ARRAY['Dr Nikhil Shetty', 'Dr Priya Menon'];
            specializations := ARRAY['Dentistry', 'Orthodontics'];
            fees := ARRAY[400, 700];
            cases := ARRAY[
                ['Toothache', 'Deep cavity in a lower molar', 'Tooth decay', 'Paracetamol 500 mg', '1 tablet', 'When in pain, up to 3 times a day', '3', 'After food'],
                ['Bleeding gums', 'Swollen gums and tartar', 'Gum inflammation', 'Chlorhexidine mouthwash 0.2%', '10 ml', 'Twice a day', '7', 'Do not swallow'],
                ['Sensitive teeth', 'Worn enamel on the front teeth', 'Tooth sensitivity', 'Potassium nitrate toothpaste', 'Pea-sized amount', 'Twice a day', '30', NULL],
                ['Braces check', 'Wires in place, no sores', 'Braces on track', 'Orthodontic wax', 'Small piece', 'When a wire rubs', '14', NULL]];
        END IF;

        INSERT INTO identity.clinics (id, name, email, phone, created_at)
        VALUES (clinic, clinic_names[c], 'demo' || c || '@smart-clinic.example', '0000000000', now());

        -- '!' is not a password hash, so no password can ever match.
        INSERT INTO identity.users (id, clinic_id, name, email, password, role, active, must_change_password, demo, created_at)
        VALUES (admin_user, clinic, 'Asha Verma', 'demo-admin' || c || '@smart-clinic.example', '!', 'CLINIC_ADMIN', TRUE, FALSE, TRUE, now()),
               (desk_user, clinic, 'Kiran Patil', 'demo-desk' || c || '@smart-clinic.example', '!', 'RECEPTIONIST', TRUE, FALSE, TRUE, now());

        INSERT INTO scheduling.clinic_settings (id, clinic_id, slot_duration_minutes, buffer_time_minutes, timezone)
        VALUES (gen_random_uuid(), clinic, 30, 0, zone);

        FOR n IN 1..array_length(patient_names, 1) LOOP
            patient := pg_temp.demo_id('patient-' || c || '-' || n);
            INSERT INTO patient.patients (id, clinic_id, name, phone, date_of_birth, gender, allergies, created_by, created_at, updated_at)
            VALUES (patient, clinic, patient_names[n], '00000000' || lpad(n::text, 2, '0'),
                    today - 7000 - n * 1100, CASE WHEN n % 2 = 1 THEN 'MALE' ELSE 'FEMALE' END,
                    CASE n WHEN 2 THEN 'Penicillin' WHEN 5 THEN 'Peanuts' WHEN 9 THEN 'Sulfa drugs' END,
                    desk_user, now() - n * INTERVAL '4 days', now());
            INSERT INTO scheduling.patient_refs (id, clinic_id, name, phone)
            VALUES (patient, clinic, patient_names[n], '00000000' || lpad(n::text, 2, '0'));
            INSERT INTO billing.patient_refs (id, clinic_id, name, phone)
            VALUES (patient, clinic, patient_names[n], '00000000' || lpad(n::text, 2, '0'));
        END LOOP;

        FOR doctor IN 1..2 LOOP
            doctor_user := pg_temp.demo_id('doctor-user-' || c || '-' || doctor);
            doctor_ref := pg_temp.demo_id('doctor-' || c || '-' || doctor);
            INSERT INTO identity.users (id, clinic_id, name, email, password, role, active, must_change_password, demo, created_at)
            VALUES (doctor_user, clinic, doctor_names[doctor], 'demo-doctor' || c || doctor || '@smart-clinic.example',
                    '!', 'DOCTOR', TRUE, FALSE, doctor = 1, now());
            INSERT INTO scheduling.doctors (id, clinic_id, user_id, name, specialization, consultation_fee, active)
            VALUES (doctor_ref, clinic, doctor_user, doctor_names[doctor], specializations[doctor], fees[doctor], TRUE);

            -- The first doctor works late, so visitors find a free time today at almost any hour.
            INSERT INTO scheduling.doctor_availability (id, clinic_id, doctor_id, day_of_week, start_time, end_time, break_start, break_end)
            SELECT gen_random_uuid(), clinic, doctor_ref, day,
                   CASE doctor WHEN 1 THEN TIME '08:00' ELSE TIME '09:00' END,
                   CASE doctor WHEN 1 THEN TIME '23:30' ELSE TIME '17:00' END,
                   TIME '13:00', TIME '14:00'
            FROM unnest(ARRAY['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY']) AS day;
        END LOOP;

        -- Oldest day first, so invoice numbers grow with the dates. Day -1 is tomorrow.
        counter := 0;
        FOR days_ago IN REVERSE 30..-1 LOOP
            visit_day := today - days_ago;
            FOR doctor IN 1..2 LOOP
                doctor_user := pg_temp.demo_id('doctor-user-' || c || '-' || doctor);
                doctor_ref := pg_temp.demo_id('doctor-' || c || '-' || doctor);

                IF days_ago = -1 THEN
                    times := ARRAY['10:00', '11:30'];
                    statuses := ARRAY['BOOKED', 'BOOKED'];
                ELSIF days_ago = 0 AND doctor = 1 THEN
                    times := ARRAY['08:00', '08:30', '09:00', '09:30', '10:00', '10:30', '15:00', '17:30', '19:00', '20:30'];
                    statuses := ARRAY['COMPLETED', 'COMPLETED', 'NO_SHOW', 'COMPLETED', 'CHECKED_IN', 'CHECKED_IN',
                                      'BOOKED', 'BOOKED', 'BOOKED', 'BOOKED'];
                ELSIF days_ago = 0 THEN
                    times := ARRAY['09:00', '11:00', '16:00'];
                    statuses := ARRAY['COMPLETED', 'CANCELLED', 'BOOKED'];
                ELSE
                    times := ARRAY['09:30', '11:00'];
                    statuses := ARRAY['COMPLETED', CASE days_ago % 7 WHEN 3 THEN 'CANCELLED' WHEN 5 THEN 'NO_SHOW' ELSE 'COMPLETED' END];
                END IF;

                FOR n IN 1..array_length(times, 1) LOOP
                    counter := counter + 1;
                    kind := 1 + counter % array_length(cases, 1);
                    who := 1 + (counter * 5) % array_length(patient_names, 1);
                    patient := pg_temp.demo_id('patient-' || c || '-' || who);
                    starts := times[n];
                    moment := (visit_day + starts) AT TIME ZONE zone;
                    appt := gen_random_uuid();
                    slot := NULL;

                    IF statuses[n] <> 'CANCELLED' THEN
                        slot := gen_random_uuid();
                        INSERT INTO scheduling.appointment_slots (id, clinic_id, doctor_id, slot_date, start_time, end_time, status)
                        VALUES (slot, clinic, doctor_ref, visit_day, starts, starts + INTERVAL '30 minutes', 'BOOKED');
                    END IF;
                    INSERT INTO scheduling.appointments (id, clinic_id, slot_id, doctor_id, patient_id, appointment_date, start_time, end_time,
                                                         status, reason, consultation_fee, version, created_by, created_at, updated_at)
                    VALUES (appt, clinic, slot, doctor_ref, patient, visit_day, starts, starts + INTERVAL '30 minutes',
                            statuses[n], cases[kind][1], fees[doctor], 0, desk_user, now(), now());

                    CONTINUE WHEN statuses[n] NOT IN ('CHECKED_IN', 'COMPLETED');

                    visit := gen_random_uuid();
                    INSERT INTO patient.visits (id, clinic_id, appointment_id, patient_id, doctor_user_id, doctor_name, visit_date, start_time,
                                                reason, status, version, created_by, created_at, updated_at)
                    VALUES (visit, clinic, appt, patient, doctor_user, doctor_names[doctor], visit_day, starts,
                            cases[kind][1], 'OPEN', 0, desk_user, moment, moment);

                    IF statuses[n] = 'CHECKED_IN' THEN
                        INSERT INTO outbox_events (topic, event_type, event_key, clinic_id, payload)
                        VALUES ('demo.events', 'AppointmentCheckedIn', clinic, clinic,
                                json_build_object('doctorUserId', doctor_user, 'patientName', patient_names[who]));
                        CONTINUE;
                    END IF;

                    UPDATE patient.visits
                    SET status = 'COMPLETED', notes = cases[kind][2], diagnosis = cases[kind][3],
                        temperature_f = CASE WHEN cases[kind][3] = 'Viral fever' THEN 101.2 ELSE 98.4 END,
                        blood_pressure = (112 + counter % 18) || '/' || (72 + counter % 12), pulse = 68 + counter % 20,
                        weight_kg = 52 + who * 2
                    WHERE id = visit;
                    INSERT INTO patient.prescription_items (id, clinic_id, visit_id, position, medicine, dose, frequency, days, instructions)
                    VALUES (gen_random_uuid(), clinic, visit, 0, cases[kind][4], cases[kind][5], cases[kind][6],
                            cases[kind][7]::integer, cases[kind][8]);

                    -- One older invoice and one of today are still to be paid.
                    paid := NOT (days_ago IN (0, 2) AND doctor = 1 AND n = 2);
                    extra := CASE WHEN counter % 4 = 0 THEN 250 ELSE 0 END;
                    invoice := gen_random_uuid();
                    invoice_number := invoice_number + 1;
                    INSERT INTO billing.invoices (id, clinic_id, appointment_id, number, patient_id, doctor_name, visit_date, status, total,
                                                  version, created_by, created_at, updated_at)
                    VALUES (invoice, clinic, appt, invoice_number, patient, doctor_names[doctor], visit_day,
                            CASE WHEN paid THEN 'PAID' ELSE 'DRAFT' END, fees[doctor] + extra, 0, doctor_user, moment, moment);
                    INSERT INTO billing.invoice_items (id, clinic_id, invoice_id, position, description, amount)
                    VALUES (gen_random_uuid(), clinic, invoice, 0, 'Consultation with ' || doctor_names[doctor], fees[doctor]);
                    IF extra > 0 THEN
                        INSERT INTO billing.invoice_items (id, clinic_id, invoice_id, position, description, amount)
                        VALUES (gen_random_uuid(), clinic, invoice, 1, CASE c WHEN 1 THEN 'Blood test' ELSE 'Dental X-ray' END, extra);
                    END IF;
                    IF paid THEN
                        INSERT INTO billing.payments (id, clinic_id, invoice_id, amount, method, received_by, received_at)
                        VALUES (gen_random_uuid(), clinic, invoice, fees[doctor] + extra,
                                (ARRAY['UPI', 'CASH', 'CARD'])[1 + counter % 3], desk_user, moment);
                    END IF;

                    IF days_ago = 0 THEN
                        INSERT INTO outbox_events (topic, event_type, event_key, clinic_id, payload)
                        SELECT 'demo.events', CASE WHEN paid THEN 'InvoicePaid' ELSE 'AppointmentCompleted' END, clinic, clinic,
                               json_build_object('patientName', patient_names[who], 'invoiceId', invoice, 'number', invoice_number,
                                                 'amount', (fees[doctor] + extra)::numeric(12, 2));
                    END IF;
                END LOOP;
            END LOOP;
        END LOOP;
        INSERT INTO billing.invoice_counters (clinic_id, last_number) VALUES (clinic, invoice_number);
    END LOOP;
END
$$;
