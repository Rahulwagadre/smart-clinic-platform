package com.smartclinic.patient;

import com.jayway.jsonpath.JsonPath;
import com.smartclinic.patient.repository.PatientRepository;
import com.smartclinic.patient.repository.VisitRepository;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real Kafka and a real database. Events start from the examples in backend/event-contracts. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = {"patient.import", "patient.events", "appointment.events", "demo.events"})
class PatientServiceTest {

    private static final Instant TIME = Instant.parse("2026-01-07T03:30:00Z");
    private static final UUID DOCTOR = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final String APPOINTMENT = "00000000-0000-0000-0000-0000000000a1";
    private static final String PATIENT = "00000000-0000-0000-0000-0000000000b1";
    private static final String VISIT = "00000000-0000-0000-0000-0000000000e1";

    @Autowired
    MockMvc mvc;
    @Autowired
    KafkaTemplate<String, String> kafka;
    @Autowired
    EmbeddedKafkaBroker broker;
    @Autowired
    PatientRepository patientRepository;
    @Autowired
    VisitRepository visitRepository;
    @Autowired
    JdbcTemplate jdbc;

    private final UUID clinic = UUID.randomUUID();

    @Test
    void patientsAreFoundByPartOfNameOrPhone() throws Exception {
        newPatient("Asha Patil");
        newPatient("Vikram Shah");

        desk("/patients?query=PATIL").andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].name").value("Asha Patil"));
        desk("/patients?query=90000").andExpect(jsonPath("$.total").value(2));
        desk("/patients?query=%25").andExpect(jsonPath("$.total").value(0));
        desk("/patients?size=1&page=1").andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].name").value("Vikram Shah"));
        desk("/patients?size=1000").andExpect(status().isBadRequest());
    }

    @Test
    void newAndCorrectedPatientsAreAnnounced() throws Exception {
        String patient = newPatient("Asa");
        call(HttpMethod.PUT, "/patients/" + patient, "RECEPTIONIST", UUID.randomUUID(), clinic, """
                {"name": "Asha", "phone": "9000000003", "dateOfBirth": "1990-05-01", "gender": "FEMALE"}
                """).andExpect(status().isOk());

        assertAnnounced("patient.events", "PatientSaved", "PatientSaved");
    }

    @Test
    void wrongDetailsAreRejectedAndDoctorsCannotEdit() throws Exception {
        call(HttpMethod.POST, "/patients", "RECEPTIONIST", UUID.randomUUID(), clinic, """
                {"name": " ", "phone": "abc", "dateOfBirth": "2999-01-01"}
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.length()").value(3));
        call(HttpMethod.POST, "/patients", "DOCTOR", DOCTOR, clinic, """
                {"name": "Asha", "phone": "9000000002"}
                """).andExpect(status().isForbidden());
    }

    @Test
    void queueFollowsTheAppointmentTimes() throws Exception {
        checkIn(newPatient("Vikram"), "10:30:00");
        checkIn(newPatient("Asha"), "09:00:00");

        doctor("/visits/queue")
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].patientName").value("Asha"))
                .andExpect(jsonPath("$[0].reason").value("Fever"))
                .andExpect(jsonPath("$[1].patientName").value("Vikram"));
    }

    @Test
    void theNoteCanBeSavedAgainUntilTheVisitIsCompleted() throws Exception {
        String visit = checkIn(newPatient("Asha"), "09:00:00");
        save(visit, DOCTOR, NOTE).andExpect(status().isOk());
        save(visit, DOCTOR, """
                {"diagnosis": "Flu", "prescription": [{"medicine": "Rest"}]}
                """).andExpect(status().isOk());
        doctor(visit)
                .andExpect(jsonPath("$.diagnosis").value("Flu"))
                .andExpect(jsonPath("$.pulse").isEmpty())
                .andExpect(jsonPath("$.prescription.length()").value(1));

        complete(visit, DOCTOR).andExpect(jsonPath("$.status").value("COMPLETED"));

        save(visit, DOCTOR, NOTE).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VISIT_COMPLETED"));
        complete(visit, DOCTOR).andExpect(status().isConflict());
        doctor("/visits/queue").andExpect(jsonPath("$.length()").value(0));
        assertAnnounced("patient.events", "PatientSaved", "VisitCompleted");
    }

    @Test
    void aVisitNeedsADiagnosisAndPossibleVitals() throws Exception {
        String visit = checkIn(newPatient("Asha"), "09:00:00");

        complete(visit, DOCTOR).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DIAGNOSIS_MISSING"));
        save(visit, DOCTOR, """
                {"temperatureF": 37, "bloodPressure": "high", "pulse": 5, "prescription": [{"medicine": " "}]}
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.length()").value(4));
    }

    @Test
    void otherDoctorsReadOnlyCompletedVisits() throws Exception {
        String patient = newPatient("Asha");
        String visit = checkIn(patient, "09:00:00");
        UUID other = UUID.randomUUID();
        call(HttpMethod.GET, visit, "DOCTOR", other, clinic, null).andExpect(status().isNotFound());
        save(visit, other, NOTE).andExpect(status().isNotFound());
        complete(visit, other).andExpect(status().isNotFound());

        save(visit, DOCTOR, NOTE).andExpect(status().isOk());
        complete(visit, DOCTOR).andExpect(status().isOk());

        call(HttpMethod.GET, visit, "DOCTOR", other, clinic, null).andExpect(status().isOk());
        call(HttpMethod.GET, "/patients/" + patient + "/visits", "DOCTOR", other, clinic, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].prescription[0].medicine").value("Paracetamol 500 mg"));
    }

    @Test
    void medicalNotesAreClosedToTheFrontDeskAndAdmin() throws Exception {
        String patient = newPatient("Asha");
        String visit = checkIn(patient, "09:00:00");
        for (String role : List.of("RECEPTIONIST", "CLINIC_ADMIN")) {
            for (String path : List.of("/visits/queue", visit, "/patients/" + patient + "/visits")) {
                call(HttpMethod.GET, path, role, DOCTOR, clinic, null).andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void everythingStaysInItsClinic() throws Exception {
        String patient = newPatient("Asha");
        String visit = checkIn(patient, "09:00:00");
        UUID other = UUID.randomUUID();
        String month = "/patients/summary?timezone=Asia/Kolkata&month=" + YearMonth.now(ZoneId.of("Asia/Kolkata"));

        call(HttpMethod.GET, "/patients", "RECEPTIONIST", DOCTOR, other, null).andExpect(jsonPath("$.total").value(0));
        call(HttpMethod.GET, "/patients/" + patient, "RECEPTIONIST", DOCTOR, other, null).andExpect(status().isNotFound());
        call(HttpMethod.PUT, "/patients/" + patient, "RECEPTIONIST", DOCTOR, other, "{\"name\": \"X\", \"phone\": \"9000000000\"}")
                .andExpect(status().isNotFound());
        // The same doctor ID, but a login for another clinic.
        call(HttpMethod.GET, "/visits/queue", "DOCTOR", DOCTOR, other, null).andExpect(jsonPath("$.length()").value(0));
        call(HttpMethod.GET, visit, "DOCTOR", DOCTOR, other, null).andExpect(status().isNotFound());
        call(HttpMethod.PUT, visit, "DOCTOR", DOCTOR, other, NOTE).andExpect(status().isNotFound());
        call(HttpMethod.POST, visit + "/complete", "DOCTOR", DOCTOR, other, null).andExpect(status().isNotFound());
        call(HttpMethod.GET, "/patients/" + patient + "/visits", "DOCTOR", DOCTOR, other, null).andExpect(status().isNotFound());

        call(HttpMethod.GET, month, "CLINIC_ADMIN", DOCTOR, clinic, null).andExpect(jsonPath("$.newPatients").value(1));
        call(HttpMethod.GET, month, "CLINIC_ADMIN", DOCTOR, other, null).andExpect(jsonPath("$.newPatients").value(0));
        call(HttpMethod.GET, month, "RECEPTIONIST", DOCTOR, clinic, null).andExpect(status().isForbidden());
        mvc.perform(request(HttpMethod.GET, "/api/v1/patients")).andExpect(status().isUnauthorized());
        assertThat(patientRepository.findAll()).as("without a login").isEmpty();
        assertThat(visitRepository.findAll()).as("without a login").isEmpty();
    }

    @Test
    void oldRecordsArriveCompleteAndOnce() throws Exception {
        importHistory("patient.import");
        importHistory("patient.import");
        waitUntil(() -> count("processed_events", "event_id", lastEvent) == 1);

        desk("/patients/" + imported(PATIENT)).andExpect(jsonPath("$.allergies").value("Penicillin"))
                .andExpect(jsonPath("$.dateOfBirth").value("1990-05-01"));
        doctor("/patients/" + imported(PATIENT) + "/visits")
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].diagnosis").value("Viral fever"))
                .andExpect(jsonPath("$[0].temperatureF").value(101.2))
                .andExpect(jsonPath("$[0].prescription.length()").value(2))
                .andExpect(jsonPath("$[0].prescription[1].medicine").value("Rehydration salts"));
    }

    @Test
    void oldDemoMessagesWithoutAPatientAreSkippedAtOnce() throws Exception {
        Instant start = Instant.now();
        send("demo.events", "AppointmentCheckedIn", "{\"doctorUserId\": \"" + DOCTOR + "\", \"patientName\": \"Asha\"}");

        waitUntil(() -> count("processed_events", "event_id", lastEvent) == 1);
        assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(3));
        doctor("/visits/queue").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void aDemoClinicIsEmptiedAndFilledAgain() throws Exception {
        checkIn(newPatient("Left by a visitor"), "09:00:00");

        send("demo.events", "DemoClinicReset", "{}");
        importHistory("demo.events");
        waitUntil(() -> count("processed_events", "event_id", lastEvent) == 1);

        desk("/patients").andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].name").value("Asha"));
        doctor("/visits/queue").andExpect(jsonPath("$.length()").value(0));
    }

    private static final String NOTE = """
            {"temperatureF": 101.2, "bloodPressure": "120/80", "pulse": 88, "weightKg": 61.5,
             "notes": "Fever for two days", "diagnosis": "Viral fever",
             "prescription": [{"medicine": "Paracetamol 500 mg", "dose": "1 tablet", "days": 3}, {"medicine": "Rehydration salts"}]}
            """;

    private UUID lastEvent;

    private String newPatient(String name) throws Exception {
        return read(call(HttpMethod.POST, "/patients", "RECEPTIONIST", UUID.randomUUID(), clinic, """
                {"name": "%s", "phone": "9000000002"}
                """.formatted(name)).andExpect(status().isCreated()), "$.id");
    }

    /** Returns the path of the visit that opens. */
    private String checkIn(String patientId, String time) throws Exception {
        String appointment = UUID.randomUUID().toString();
        send("appointment.events", "AppointmentCheckedIn", contract("AppointmentCheckedIn")
                .replace(APPOINTMENT, appointment).replace(PATIENT, patientId).replace("09:00:00", time));
        waitUntil(() -> count("visits", "appointment_id", UUID.fromString(appointment)) == 1);
        return "/visits/" + jdbc.queryForObject("SELECT id FROM visits WHERE appointment_id = ?", UUID.class, UUID.fromString(appointment));
    }

    private void importHistory(String topic) throws Exception {
        send(topic, "PatientImported", withOwnIds(contract("PatientImported")));
        send(topic, "VisitImported", withOwnIds(contract("VisitImported")));
    }

    private String withOwnIds(String payload) {
        return payload.replace(APPOINTMENT, imported(APPOINTMENT)).replace(PATIENT, imported(PATIENT)).replace(VISIT, imported(VISIT));
    }

    /** The same example gets different IDs in each test. */
    private String imported(String id) {
        return UUID.nameUUIDFromBytes((clinic + id).getBytes()).toString();
    }

    private static String contract(String type) throws Exception {
        return Files.readString(Path.of("../event-contracts", type + ".json"));
    }

    private void send(String topic, String type, String payload) {
        lastEvent = UUID.randomUUID();
        ProducerRecord<String, String> message = new ProducerRecord<>(topic, null, TIME.toEpochMilli(), clinic.toString(), payload);
        message.headers().add("eventId", lastEvent.toString().getBytes());
        message.headers().add("eventType", type.getBytes());
        message.headers().add("clinicId", clinic.toString().getBytes());
        kafka.send(message).join();
    }

    private int count(String table, String column, UUID value) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, value);
    }

    /** Expects exactly these events of this clinic in the topic, in this order. */
    private void assertAnnounced(String topic, String... expected) throws Exception {
        waitUntil(() -> jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE clinic_id = ?", Integer.class, clinic) == 0);
        List<String> types = new ArrayList<>();
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(
                KafkaTestUtils.consumerProps(broker, UUID.randomUUID().toString(), true),
                new StringDeserializer(), new StringDeserializer()).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumer, topic);
            waitUntil(() -> {
                consumer.poll(Duration.ofMillis(500)).forEach(message -> {
                    if (clinic.toString().equals(new String(message.headers().lastHeader("clinicId").value()))) {
                        types.add(new String(message.headers().lastHeader("eventType").value()));
                    }
                });
                return types.size() >= expected.length;
            });
        }
        assertThat(types).containsExactly(expected);
    }

    private static void waitUntil(Callable<Boolean> condition) throws Exception {
        Instant end = Instant.now().plus(Duration.ofSeconds(20));
        while (!condition.call()) {
            assertThat(Instant.now()).as("gave up waiting").isBefore(end);
            Thread.sleep(100);
        }
    }

    private ResultActions desk(String path) throws Exception {
        return call(HttpMethod.GET, path, "RECEPTIONIST", UUID.randomUUID(), clinic, null);
    }

    private ResultActions doctor(String path) throws Exception {
        return call(HttpMethod.GET, path, "DOCTOR", DOCTOR, clinic, null);
    }

    private ResultActions save(String visit, UUID user, String note) throws Exception {
        return call(HttpMethod.PUT, visit, "DOCTOR", user, clinic, note);
    }

    private ResultActions complete(String visit, UUID user) throws Exception {
        return call(HttpMethod.POST, visit + "/complete", "DOCTOR", user, clinic, null);
    }

    private ResultActions call(HttpMethod method, String path, String role, UUID user, UUID clinicId, String body)
            throws Exception {
        MockHttpServletRequestBuilder builder = request(method, "/api/v1" + path).with(jwt()
                .jwt(token -> token.subject(user.toString()).claim("clinicId", clinicId.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role)));
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(builder);
    }

    private static <T> T read(ResultActions result, String jsonPath) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), jsonPath);
    }
}
