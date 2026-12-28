package com.smartclinic;

import com.jayway.jsonpath.JsonPath;
import com.smartclinic.demo.DemoData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@TestPropertySource(properties = "app.demo.enabled=true")
class DemoTest extends ApiTest {

    @Autowired
    DemoData demoData;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void eachRoleOfBothClinicsIsOneClickAway() throws Exception {
        get("/auth/demo-accounts", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].clinicName").value("Lakeside Dental Care"));

        String admin = login("Sunrise Family Clinic", "CLINIC_ADMIN");
        get("/me", admin).andExpect(jsonPath("$.demo").value(true));
        get("/appointments/summary?date=" + today(), admin)
                .andExpect(jsonPath("$.CHECKED_IN").value(2)).andExpect(jsonPath("$.BOOKED").value(5));
        get("/appointments?date=" + today(), login("Sunrise Family Clinic", "DOCTOR"))
                .andExpect(jsonPath("$.length()").value(10));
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
        TestClinic other = newClinic();
        newDoctor(other);
        String admin = login("Sunrise Family Clinic", "CLINIC_ADMIN");
        put("/clinic-settings", admin, "{\"slotDurationMinutes\": 60, \"bufferTimeMinutes\": 0}").andExpect(status().isOk());

        demoData.reset();

        get("/clinic-settings", admin).andExpect(jsonPath("$.slotDurationMinutes").value(30));
        get("/doctors", admin).andExpect(jsonPath("$.length()").value(2));
        get("/doctors", other.token()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void visitorsCannotLockEachOtherOut() throws Exception {
        String admin = login("Sunrise Family Clinic", "CLINIC_ADMIN");
        List<String> ids = read(get("/staff", admin), "$[?(@.name == 'Dr Meera Rao')].id");
        String staff = "/staff/" + ids.getFirst();
        call(HttpMethod.PATCH, staff, admin, """
                {"name": "X", "active": false}
                """).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DEMO_LOGIN"));
        post(staff + "/reset-password", admin, null).andExpect(status().isConflict());
        post("/auth/login", null, loginBody("demo-admin1@smart-clinic.example", "!")).andExpect(status().isUnauthorized());
    }

    @Test
    void demoLoginOpensNoOtherAccount() throws Exception {
        String realUser = read(get("/me", newClinic().token()), "$.userId");
        demoLogin(realUser).andExpect(status().isNotFound());
    }

    /** Fails when someone adds a table and forgets the reset. */
    @Test
    void theResetKnowsEveryTableWithClinicData() throws Exception {
        List<String> tables = jdbc.queryForList("""
                SELECT table_schema || '.' || table_name FROM information_schema.columns
                WHERE column_name = 'clinic_id' AND table_schema IN ('identity', 'scheduling')
                """, String.class);
        String script = new String(getClass().getResourceAsStream("/demo/reset-demo-clinics.sql").readAllBytes());
        assertThat(tables).isNotEmpty().allSatisfy(table -> assertThat(script).contains("DELETE FROM " + table + " "));
    }

    private static LocalDate today() {
        return LocalDate.now(TestClock.CLINIC_ZONE);
    }

    private String login(String clinic, String role) throws Exception {
        List<String> ids = read(get("/auth/demo-accounts", null),
                "$[?(@.clinicName == '" + clinic + "' && @.role == '" + role + "')].userId");
        return read(demoLogin(ids.getFirst()).andExpect(status().isOk()), "$.token");
    }

    private ResultActions demoLogin(String userId) throws Exception {
        return post("/auth/demo-login", null, "{\"userId\": \"" + userId + "\"}");
    }
}
