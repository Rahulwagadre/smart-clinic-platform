package com.smartclinic;

import com.jayway.jsonpath.JsonPath;
import com.smartclinic.scheduling.messaging.SchedulingListener;
import org.apache.kafka.clients.consumer.ConsumerRecord;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the real application and database, and offers short helpers for calling the API. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ApiTest.ClockConfig.class)
abstract class ApiTest {

    static final String PASSWORD = "Password123";
    static final LocalDate MONDAY = TestClock.MONDAY;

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
    SchedulingListener schedulingListener;

    static final PatientServiceStub PATIENT_SERVICE = new PatientServiceStub();

    @DynamicPropertySource
    static void patientService(DynamicPropertyRegistry registry) {
        registry.add("app.services.patient", PATIENT_SERVICE::url);
    }

    @BeforeEach
    void reset() {
        clock.reset();
        PATIENT_SERVICE.reset();
    }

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

    record TestStaff(String id, String email, String token) {
    }

    /** Creates a staff member and replaces their temporary password. */
    TestStaff newStaff(TestClinic clinic, String role) throws Exception {
        String email = newEmail();
        ResultActions created = post("/staff", clinic.token(), """
                {"name": "Test %s", "email": "%s", "role": "%s"}
                """.formatted(role, email, role)).andExpect(status().isCreated());
        String id = read(created, "$.staff.id");
        String temporaryPassword = read(created, "$.temporaryPassword");

        String firstToken = read(post("/auth/login", null, loginBody(email, temporaryPassword)), "$.token");
        String token = read(post("/auth/change-password", firstToken, """
                {"currentPassword": "%s", "newPassword": "%s"}
                """.formatted(temporaryPassword, PASSWORD)).andExpect(status().isOk()), "$.token");
        return new TestStaff(id, email, token);
    }

    /** Creates a doctor who works 09:00 to 11:00 every day, with a break from 10:00 to 10:30. */
    String newDoctor(TestClinic clinic) throws Exception {
        List<String> before = read(get("/doctors", clinic.token()), "$[*].id");
        post("/staff", clinic.token(), """
                {"name": "Dr Test", "email": "%s", "role": "DOCTOR"}
                """.formatted(newEmail())).andExpect(status().isCreated());
        List<String> after = read(get("/doctors", clinic.token()), "$[*].id");
        String doctorId = after.stream().filter(id -> !before.contains(id)).findFirst().orElseThrow();
        for (DayOfWeek day : DayOfWeek.values()) {
            put("/doctors/" + doctorId + "/availability/" + day, clinic.token(), HOURS).andExpect(status().isOk());
        }
        return doctorId;
    }

    /** The patient service has announced a new patient. */
    String newPatient(TestClinic clinic, String name) throws Exception {
        String id = UUID.randomUUID().toString();
        receive(clinic, "PatientSaved", """
                {"patientId": "%s", "name": "%s", "phone": "9000000002"}
                """.formatted(id, name));
        return id;
    }

    /** Hands over an event as if it had arrived from the patient service through Kafka. */
    void receive(TestClinic clinic, String type, String payload) throws Exception {
        String clinicId = read(get("/me", clinic.token()), "$.clinicId");
        ConsumerRecord<String, String> message = new ConsumerRecord<>("patient.events", 0, 0, "key", payload);
        message.headers().add("eventId", UUID.randomUUID().toString().getBytes());
        message.headers().add("eventType", type.getBytes());
        message.headers().add("clinicId", clinicId.getBytes());
        schedulingListener.on(message);
    }

    record TestVisit(TestStaff doctor, String doctorId, String patientId, String appointmentId) {
    }

    /** A patient is booked at 09:00 today with a doctor who charges 500, and has arrived. */
    TestVisit checkedInVisit(TestClinic clinic) throws Exception {
        TestStaff doctor = newStaff(clinic, "DOCTOR");
        List<String> ids = read(get("/doctors", clinic.token()), "$[?(@.name == 'Test DOCTOR')].id");
        String doctorId = ids.getFirst();
        put("/doctors/" + doctorId, clinic.token(), """
                {"specialization": "General", "consultationFee": 500}
                """).andExpect(status().isOk());
        put("/doctors/" + doctorId + "/availability/MONDAY", clinic.token(), HOURS).andExpect(status().isOk());
        String patientId = newPatient(clinic, "Asha");
        String appointmentId = read(book(clinic, slotAt(clinic, doctorId, MONDAY, "09:00"), patientId)
                .andExpect(status().isCreated()), "$.id");
        post("/appointments/" + appointmentId + "/check-in", clinic.token(), null).andExpect(status().isOk());
        return new TestVisit(doctor, doctorId, patientId, appointmentId);
    }

    /** The doctor has completed the visit in the patient service. */
    void completeVisit(TestClinic clinic, TestVisit visit) throws Exception {
        receive(clinic, "VisitCompleted", "{\"appointmentId\": \"" + visit.appointmentId() + "\"}");
    }

    ResultActions slots(TestClinic clinic, String doctorId, LocalDate date) throws Exception {
        return get("/doctors/" + doctorId + "/slots?date=" + date, clinic.token());
    }

    String slotAt(TestClinic clinic, String doctorId, LocalDate date, String time) throws Exception {
        List<String> ids = read(slots(clinic, doctorId, date).andExpect(status().isOk()),
                "$[?(@.startTime == '" + time + ":00')].id");
        return ids.getFirst();
    }

    ResultActions book(TestClinic clinic, String slotId, String patientId) throws Exception {
        return post("/appointments", clinic.token(), """
                {"slotId": "%s", "patientId": "%s", "reason": "Fever"}
                """.formatted(slotId, patientId));
    }

    /** Starts all calls together and waits for every answer. */
    static <T> List<T> inParallel(int times, Callable<T> call) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(times)) {
            List<T> results = new ArrayList<>();
            for (Future<T> future : executor.invokeAll(Collections.nCopies(times, call))) {
                results.add(future.get());
            }
            return results;
        }
    }

    static final String HOURS = """
            {"startTime": "09:00", "endTime": "11:00", "breakStart": "10:00", "breakEnd": "10:30"}
            """;
}
