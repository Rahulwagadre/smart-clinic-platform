package com.smartclinic;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the real application and database, and offers short helpers for calling the API. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiTest {

    static final String PASSWORD = "Password123";
    static final String MONDAY = "2030-01-07";

    @Autowired
    MockMvc mvc;

    record TestClinic(String email, String token) {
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

    ResultActions put(String path, String token, String body) throws Exception {
        return call(HttpMethod.PUT, path, token, body);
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

    String newDoctor(TestClinic clinic) throws Exception {
        return read(post("/doctors", clinic.token(), """
                {"name": "Dr Test", "email": "doctor@example.com", "phone": "9000000001", "specialization": "General"}
                """).andExpect(status().isCreated()), "$.id");
    }

    void saveSettings(TestClinic clinic, int slotMinutes) throws Exception {
        put("/clinic-settings", clinic.token(), """
                {"slotDurationMinutes": %d, "bufferTimeMinutes": 0, "maxPatientsPerDay": 20,
                 "startTime": "09:00", "endTime": "18:00", "workingDays": "MON,TUE,WED"}
                """.formatted(slotMinutes)).andExpect(status().isOk());
    }

    void saveMondayHours(TestClinic clinic, String doctorId) throws Exception {
        put("/doctors/" + doctorId + "/availability", clinic.token(), MONDAY_HOURS).andExpect(status().isOk());
    }

    static final String MONDAY_HOURS = """
            {"dayOfWeek": "MONDAY", "startTime": "09:00", "endTime": "11:00",
             "breakStart": "10:00", "breakEnd": "10:30"}
            """;
}
