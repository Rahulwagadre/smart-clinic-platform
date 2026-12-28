package com.smartclinic.scheduling;

import com.jayway.jsonpath.JsonPath;
import com.smartclinic.common.demo.DemoData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@TestPropertySource(properties = "app.demo.enabled=true")
class DemoTest extends ApiTest {

    private static final String SUNRISE = "md5('smart-clinic-demo-clinic-1')::uuid";

    @Autowired
    DemoData demoData;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void todayIsReadyForEveryRole() {
        String today = "scheduling.appointments WHERE clinic_id = " + SUNRISE + " AND appointment_date = '"
                + LocalDate.now(TestClock.CLINIC_ZONE) + "'";
        assertThat(count(today + " AND status = 'CHECKED_IN'")).isEqualTo(2);
        assertThat(count(today + " AND status = 'BOOKED'")).isEqualTo(5);
        assertThat(count(today + " AND status = 'COMPLETED'")).isEqualTo(4);
    }

    @Test
    void doctorsUseTheSameIdsAndNamesAsTheirLogins() throws Exception {
        String logins = Files.readString(Path.of("../identity-service/src/main/resources/demo/reset.sql"));
        for (int clinic = 1; clinic <= 2; clinic++) {
            for (int doctor = 1; doctor <= 2; doctor++) {
                String name = jdbc.queryForObject("SELECT name FROM scheduling.doctors WHERE user_id = md5(?)::uuid", String.class,
                        "smart-clinic-demo-doctor-user-" + clinic + "-" + doctor);
                assertThat(logins).contains("('doctor-user', " + clinic + ", '-" + doctor + "', '" + name + "', 'DOCTOR'");
            }
        }
    }

    /** The other services fill their part of the demo from these messages. */
    @ParameterizedTest
    @ValueSource(strings = {"PatientImported", "VisitImported", "DemoInvoice", "AppointmentCheckedIn"})
    void demoMessagesMatchTheContract(String type) throws Exception {
        Set<String> contract = JsonPath.<Map<String, Object>>read(
                Files.readString(Path.of("../event-contracts", type + ".json")), "$").keySet();

        List<String> payloads = jdbc.queryForList(
                "SELECT payload FROM outbox_events WHERE topic = 'demo.events' AND event_type = ?", String.class, type);

        assertThat(payloads).isNotEmpty().allSatisfy(payload ->
                assertThat(JsonPath.<Map<String, Object>>read(payload, "$").keySet()).isEqualTo(contract));
    }

    @Test
    void aResetRestoresTheDemoAndLeavesOtherClinicsAlone() throws Exception {
        newDoctor(newClinic());
        int others = count("scheduling.doctors WHERE clinic_id <> " + SUNRISE);
        jdbc.update("UPDATE scheduling.clinic_settings SET slot_duration_minutes = 60 WHERE clinic_id = " + SUNRISE);

        demoData.reset();

        assertThat(count("scheduling.clinic_settings WHERE slot_duration_minutes = 30 AND clinic_id = " + SUNRISE)).isEqualTo(1);
        assertThat(count("scheduling.doctors WHERE clinic_id = " + SUNRISE)).isEqualTo(2);
        assertThat(count("scheduling.doctors WHERE clinic_id <> " + SUNRISE)).isEqualTo(others);
    }

    /** Fails when someone adds a table and forgets the reset. */
    @Test
    void theResetKnowsEveryTableWithClinicData() throws Exception {
        List<String> tables = jdbc.queryForList("""
                SELECT table_schema || '.' || table_name FROM information_schema.columns
                WHERE column_name = 'clinic_id' AND table_schema = 'scheduling'
                """, String.class);
        String script = new String(getClass().getResourceAsStream("/demo/reset.sql").readAllBytes());
        assertThat(tables).isNotEmpty().allSatisfy(table -> assertThat(script).contains("DELETE FROM " + table + " "));
    }

    private int count(String fromWhere) {
        return jdbc.queryForObject("SELECT count(*) FROM " + fromWhere, Integer.class);
    }
}
