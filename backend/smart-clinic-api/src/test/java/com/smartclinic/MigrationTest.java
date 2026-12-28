package com.smartclinic;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Upgrades a database that already holds data from before tenant isolation. */
@SpringBootTest
@ActiveProfiles("test")
class MigrationTest {

    private static final String SCHEMA = "migration_test";

    @Autowired
    DataSource dataSource;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void existingRowsGetTheirClinicAndDuplicateSlotsGo() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
        flyway("5").migrate();
        jdbc.execute("""
                INSERT INTO migration_test.clinics (id, name, email, phone)
                VALUES ('00000000-0000-0000-0000-0000000000c1', 'Old Clinic', 'old@example.com', '9');
                INSERT INTO migration_test.users (id, clinic_id, name, email, password, role)
                VALUES (gen_random_uuid(), '00000000-0000-0000-0000-0000000000c1', 'Admin', ' Old@Example.com', 'x', 'CLINIC_ADMIN');
                INSERT INTO migration_test.doctors (id, clinic_id, name, email, phone, specialization)
                VALUES ('00000000-0000-0000-0000-0000000000d1', '00000000-0000-0000-0000-0000000000c1', 'Dr', 'd@example.com', '9', 'General');
                INSERT INTO migration_test.doctor_availability (id, doctor_id, day_of_week, start_time, end_time)
                VALUES (gen_random_uuid(), '00000000-0000-0000-0000-0000000000d1', 'MONDAY', '09:00', '10:00');
                INSERT INTO migration_test.appointment_slots (id, doctor_id, slot_date, start_time, end_time, booked)
                VALUES (gen_random_uuid(), '00000000-0000-0000-0000-0000000000d1', '2026-01-05', '09:00', '09:30', false),
                       (gen_random_uuid(), '00000000-0000-0000-0000-0000000000d1', '2026-01-05', '09:00', '09:30', true),
                       (gen_random_uuid(), '00000000-0000-0000-0000-0000000000d1', '2026-01-05', '09:30', '10:00', false);
                """);

        flyway("latest").migrate();

        assertThat(jdbc.queryForObject("SELECT email FROM migration_test.users", String.class)).isEqualTo("old@example.com");
        assertThat(count("doctor_availability WHERE clinic_id = '00000000-0000-0000-0000-0000000000c1'")).isEqualTo(1);
        assertThat(count("appointment_slots WHERE clinic_id = '00000000-0000-0000-0000-0000000000c1'")).isEqualTo(2);
        assertThat(count("appointment_slots WHERE start_time = '09:00' AND booked")).isEqualTo(1);
    }

    private Flyway flyway(String target) {
        return Flyway.configure().dataSource(dataSource).schemas(SCHEMA).target(target).load();
    }

    private int count(String fromWhere) {
        return jdbc.queryForObject("SELECT count(*) FROM migration_test." + fromWhere, Integer.class);
    }
}
