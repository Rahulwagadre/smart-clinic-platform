package com.smartclinic.scheduling;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/** Upgrades a separate database that already holds data from the first version. */
@SpringBootTest
@ActiveProfiles("test")
class MigrationTest {

    private static final String DATABASE = "smart_clinic_migration_test";

    @Autowired
    JdbcTemplate server;
    @Value("${spring.datasource.url}")
    String url;
    @Value("${spring.datasource.username}")
    String username;
    @Value("${spring.datasource.password}")
    String password;

    private JdbcTemplate old;

    @Test
    void existingDataSurvivesTheUpgrade() {
        createDatabase();
        migrateTo("5");
        old.execute("""
                INSERT INTO clinics (id, name, email, phone)
                VALUES ('00000000-0000-0000-0000-0000000000c1', 'Old Clinic', 'old@example.com', '9');
                INSERT INTO users (id, clinic_id, name, email, password, role)
                VALUES (gen_random_uuid(), '00000000-0000-0000-0000-0000000000c1', 'Admin', ' Old@Example.com', 'x', 'CLINIC_ADMIN');
                INSERT INTO clinic_configurations (id, clinic_id, slot_duration_minutes, buffer_time_minutes,
                                                   max_patients_per_day, start_time, end_time, working_days)
                VALUES (gen_random_uuid(), '00000000-0000-0000-0000-0000000000c1', 20, 5, 30, '09:00', '18:00', 'MON');
                INSERT INTO doctors (id, clinic_id, name, email, phone, specialization)
                VALUES ('00000000-0000-0000-0000-0000000000d1', '00000000-0000-0000-0000-0000000000c1', 'Dr', 'd@example.com', '9', 'General');
                INSERT INTO doctor_availability (id, doctor_id, day_of_week, start_time, end_time)
                VALUES (gen_random_uuid(), '00000000-0000-0000-0000-0000000000d1', 'MONDAY', '09:00', '10:00');
                INSERT INTO appointment_slots (id, doctor_id, slot_date, start_time, end_time, booked)
                VALUES (gen_random_uuid(), '00000000-0000-0000-0000-0000000000d1', '2026-01-05', '09:00', '09:30', false),
                       (gen_random_uuid(), '00000000-0000-0000-0000-0000000000d1', '2026-01-05', '09:00', '09:30', true),
                       (gen_random_uuid(), '00000000-0000-0000-0000-0000000000d1', '2026-01-05', '09:30', '10:00', false);
                """);

        migrateTo("latest");

        String clinic = " WHERE clinic_id = '00000000-0000-0000-0000-0000000000c1'";
        assertThat(count("identity.users" + clinic + " AND email = 'old@example.com' AND active")).isEqualTo(1);
        assertThat(count("scheduling.clinic_settings" + clinic + " AND slot_duration_minutes = 20")).isEqualTo(1);
        assertThat(count("scheduling.doctors" + clinic + " AND active")).isEqualTo(1);
        assertThat(count("scheduling.doctor_availability" + clinic)).isEqualTo(1);
        assertThat(count("scheduling.appointment_slots" + clinic + " AND status = 'BOOKED'")).isEqualTo(1);
        assertThat(count("scheduling.appointment_slots" + clinic + " AND status = 'OPEN'")).isEqualTo(1);
    }

    @Test
    void patientsAndOpenVisitsLeaveForThePatientService() {
        createDatabase();
        migrateTo("7");
        old.execute("""
                INSERT INTO scheduling.doctors (id, clinic_id, user_id, name, specialization, active)
                VALUES ('00000000-0000-0000-0000-0000000000d1', '00000000-0000-0000-0000-0000000000c1', gen_random_uuid(), 'Dr', 'General', true);
                INSERT INTO patient.patients (id, clinic_id, name, phone, created_by, created_at, updated_at)
                VALUES ('00000000-0000-0000-0000-0000000000e1', '00000000-0000-0000-0000-0000000000c1', 'Asha', '9', gen_random_uuid(), now(), now());
                INSERT INTO scheduling.patient_refs (id, clinic_id, name, phone)
                VALUES ('00000000-0000-0000-0000-0000000000e1', '00000000-0000-0000-0000-0000000000c1', 'Asha', '9');
                INSERT INTO scheduling.appointment_slots (id, clinic_id, doctor_id, slot_date, start_time, end_time, status)
                VALUES ('00000000-0000-0000-0000-0000000000f1', '00000000-0000-0000-0000-0000000000c1',
                        '00000000-0000-0000-0000-0000000000d1', '2026-01-05', '09:00', '09:30', 'BOOKED');
                INSERT INTO scheduling.appointments (id, clinic_id, slot_id, doctor_id, patient_id, appointment_date, start_time,
                                                     end_time, status, consultation_fee, version, created_by, created_at, updated_at)
                VALUES (gen_random_uuid(), '00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-0000000000f1',
                        '00000000-0000-0000-0000-0000000000d1', '00000000-0000-0000-0000-0000000000e1', '2026-01-05', '09:00',
                        '09:30', 'CHECKED_IN', 500, 0, gen_random_uuid(), now(), now());
                """);

        migrateTo("latest");

        assertThat(count("outbox_events WHERE event_type = 'PatientImported' AND payload LIKE '%Asha%'")).isEqualTo(1);
        assertThat(count("outbox_events WHERE event_type = 'VisitImported' AND payload LIKE '%\"OPEN\"%'")).isEqualTo(1);
    }

    private void createDatabase() {
        server.execute("DROP DATABASE IF EXISTS " + DATABASE);
        server.execute("CREATE DATABASE " + DATABASE);
        old = new JdbcTemplate(new DriverManagerDataSource(
                url.substring(0, url.lastIndexOf('/') + 1) + DATABASE, username, password));
    }

    private void migrateTo(String target) {
        Flyway.configure().dataSource(old.getDataSource()).target(target).load().migrate();
    }

    private int count(String fromWhere) {
        return old.queryForObject("SELECT count(*) FROM " + fromWhere, Integer.class);
    }
}
