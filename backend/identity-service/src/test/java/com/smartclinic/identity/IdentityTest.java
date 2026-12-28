package com.smartclinic.identity;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the real application and database, and offers short helpers for calling the API. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IdentityTest.ClockConfig.class)
abstract class IdentityTest {

    static final String PASSWORD = "Password123";

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        TestClock testClock() {
            return new TestClock();
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    TestClock clock;
    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void resetClock() {
        clock.reset();
    }

    record TestClinic(String email, String token) {
    }

    record TestStaff(String id, String email, String token) {
    }

    ResultActions call(HttpMethod method, String path, String token, String body) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, "/api/v1" + path);
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(builder);
    }

    ResultActions get(String path, String token) throws Exception {
        return call(HttpMethod.GET, path, token, null);
    }

    ResultActions post(String path, String token, String body) throws Exception {
        return call(HttpMethod.POST, path, token, body);
    }

    static <T> T read(ResultActions result, String jsonPath) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), jsonPath);
    }

    static String newEmail() {
        return "admin-" + UUID.randomUUID() + "@example.com";
    }

    static String signupBody(String email) {
        return """
                {"clinicName": "Test Clinic", "email": "%s", "password": "%s", "phone": "9000000000"}
                """.formatted(email, PASSWORD);
    }

    static String loginBody(String email, String password) {
        return """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
    }

    TestClinic newClinic() throws Exception {
        String email = newEmail();
        post("/clinics", null, signupBody(email)).andExpect(status().isCreated());
        String token = read(post("/auth/login", null, loginBody(email, PASSWORD)).andExpect(status().isOk()), "$.token");
        return new TestClinic(email, token);
    }

    /** Creates a staff member and replaces their temporary password. */
    TestStaff newStaff(TestClinic clinic, String role) throws Exception {
        String email = newEmail();
        ResultActions created = post("/staff", clinic.token(), """
                {"name": "Test %s", "email": "%s", "role": "%s"}
                """.formatted(role, email, role)).andExpect(status().isCreated());
        String temporaryPassword = read(created, "$.temporaryPassword");
        String firstToken = read(post("/auth/login", null, loginBody(email, temporaryPassword)), "$.token");
        String token = read(post("/auth/change-password", firstToken, """
                {"currentPassword": "%s", "newPassword": "%s"}
                """.formatted(temporaryPassword, PASSWORD)).andExpect(status().isOk()), "$.token");
        return new TestStaff(read(created, "$.staff.id"), email, token);
    }

    /** The types of the events about one user that wait for Kafka. */
    List<String> events(String userId) {
        return jdbc.queryForList("SELECT event_type FROM outbox_events WHERE topic = 'identity.events' AND event_key = ? ORDER BY id",
                String.class, UUID.fromString(userId));
    }
}
