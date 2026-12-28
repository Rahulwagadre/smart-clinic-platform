package com.smartclinic.notification;

import com.jayway.jsonpath.JsonPath;
import com.smartclinic.notification.repository.NotificationRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.ContainerTestUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real Kafka and a real database. Events are the examples in backend/event-contracts. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = {"appointment.events", "billing.events", "demo.events", "appointment.events-dlt"})
class NotificationTest {

    private static final UUID DOCTOR = id("d1");
    private static final Instant TIME = Instant.parse("2026-01-07T03:30:00Z");

    @Autowired
    MockMvc mvc;
    @Autowired
    KafkaTemplate<String, String> kafka;
    @Autowired
    KafkaListenerEndpointRegistry listeners;
    @Autowired
    EmbeddedKafkaBroker broker;
    @Autowired
    NotificationRepository repository;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    MeterRegistry metrics;

    private final UUID clinic = UUID.randomUUID();

    @Test
    void everyEventTellsTheRightPerson() throws Exception {
        for (String type : List.of("AppointmentBooked", "AppointmentMoved", "AppointmentCancelled", "AppointmentCheckedIn")) {
            send("appointment.events", type, UUID.randomUUID());
        }
        send("billing.events", "InvoiceDrafted", UUID.randomUUID());
        send("billing.events", "InvoicePaid", UUID.randomUUID());
        waitForAlerts(7);

        assertThat(texts(DOCTOR, "DOCTOR")).containsExactlyInAnyOrder(
                "New appointment: Asha, 7 Jan at 09:00", "Moved: Asha to 7 Jan at 10:30",
                "Cancelled: Asha, 7 Jan at 09:00", "Asha has arrived");
        assertThat(texts(id("d2"), "DOCTOR")).containsExactly("Asha was moved to another doctor");
        assertThat(texts(UUID.randomUUID(), "RECEPTIONIST")).containsExactly("Invoice ready for Asha");
        assertThat(texts(UUID.randomUUID(), "CLINIC_ADMIN")).containsExactly("Asha paid ₹650.50 (invoice 7)");
    }

    @Test
    void theSameEventTwiceGivesOneAlert() throws Exception {
        UUID eventId = UUID.randomUUID();
        send("appointment.events", "AppointmentCheckedIn", eventId);
        send("appointment.events", "AppointmentCheckedIn", eventId);
        send("appointment.events", "AppointmentCancelled", UUID.randomUUID());
        waitForAlerts(2);

        assertThat(texts(DOCTOR, "DOCTOR")).containsExactlyInAnyOrder("Asha has arrived", "Cancelled: Asha, 7 Jan at 09:00");
    }

    @Test
    void eventsSentWhileTheServiceIsDownArriveAfterItsStart() throws Exception {
        listeners.stop();
        send("appointment.events", "AppointmentBooked", UUID.randomUUID());
        assertThat(count()).isZero();

        listeners.start();

        waitForAlerts(1);
        call(HttpMethod.GET, "", DOCTOR, "DOCTOR", clinic)
                .andExpect(jsonPath("$.items[0].createdAt").value(TIME.toString()));
    }

    @Test
    void aBrokenEventMovesAsideAndTheNextOnesStillArrive() throws Exception {
        for (MessageListenerContainer container : listeners.getListenerContainers()) {
            ContainerTestUtils.waitForAssignment(container, 3);
        }
        Long before = deadLetters();
        kafka.send(message("appointment.events", "AppointmentBooked", UUID.randomUUID(), "{\"date\": \"not a date\"}")).join();
        send("appointment.events", "AppointmentCheckedIn", UUID.randomUUID());

        waitForAlerts(1);
        assertThat(texts(DOCTOR, "DOCTOR")).containsExactly("Asha has arrived");
        assertThat(deadLetters()).isEqualTo(before + 1);
        assertThat(metrics.get("events.dead.letters").counter().count()).as("what an alert sees").isEqualTo(1);
    }

    @Test
    void alertsStayWithTheirOwnerAndClinic() throws Exception {
        send("appointment.events", "AppointmentCheckedIn", UUID.randomUUID());
        waitForAlerts(1);
        String id = JsonPath.read(call(HttpMethod.GET, "", DOCTOR, "DOCTOR", clinic)
                .andExpect(jsonPath("$.unread").value(1)).andReturn().getResponse().getContentAsString(), "$.items[0].id");

        UUID otherClinic = UUID.randomUUID();
        assertThat(texts(UUID.randomUUID(), "DOCTOR")).isEmpty();
        call(HttpMethod.GET, "", DOCTOR, "DOCTOR", otherClinic).andExpect(jsonPath("$.items.length()").value(0));
        call(HttpMethod.POST, "/" + id + "/read", DOCTOR, "DOCTOR", otherClinic).andExpect(status().isNotFound());
        call(HttpMethod.POST, "/" + id + "/read", UUID.randomUUID(), "CLINIC_ADMIN", clinic).andExpect(status().isNotFound());

        call(HttpMethod.POST, "/" + id + "/read", DOCTOR, "DOCTOR", clinic).andExpect(status().isNoContent());
        call(HttpMethod.GET, "", DOCTOR, "DOCTOR", clinic)
                .andExpect(jsonPath("$.unread").value(0)).andExpect(jsonPath("$.items[0].read").value(true));
        assertThat(repository.findAll()).as("without a login").isEmpty();
    }

    @Test
    void aDemoResetDeletesOnlyThatClinicsAlerts() throws Exception {
        send("appointment.events", "AppointmentCheckedIn", UUID.randomUUID());
        waitForAlerts(1);
        int all = countAll();

        kafka.send(message("demo.events", "DemoClinicReset", UUID.randomUUID(), "{}")).join();

        waitForAlerts(0);
        assertThat(countAll()).isEqualTo(all - 1);
    }

    @Test
    void requestsNeedALogin() throws Exception {
        mvc.perform(request(HttpMethod.GET, "/api/v1/notifications")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(startsWith("Please log in")));
    }

    @Test
    void monitoringNeedsNoLoginAndSeesHandledAndFailedEvents() throws Exception {
        send("appointment.events", "AppointmentBooked", UUID.randomUUID());
        waitForAlerts(1);

        mvc.perform(request(HttpMethod.GET, "/actuator/prometheus")).andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("events_dead_letters_total"),
                        containsString("spring_kafka_listener_seconds_count"),
                        containsString("kafka_consumer_fetch_manager_records_lag"))));
        mvc.perform(request(HttpMethod.GET, "/actuator/info")).andExpect(status().isUnauthorized());
    }

    private void send(String topic, String type, UUID eventId) throws Exception {
        kafka.send(message(topic, type, eventId, Files.readString(Path.of("../event-contracts", type + ".json")))).join();
    }

    private ProducerRecord<String, String> message(String topic, String type, UUID eventId, String payload) {
        ProducerRecord<String, String> message = new ProducerRecord<>(topic, null, TIME.toEpochMilli(), clinic.toString(), payload);
        message.headers().add("eventId", eventId.toString().getBytes());
        message.headers().add("eventType", type.getBytes());
        message.headers().add("clinicId", clinic.toString().getBytes());
        return message;
    }

    private List<String> texts(UUID user, String role) throws Exception {
        return JsonPath.read(call(HttpMethod.GET, "", user, role, clinic).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.items[*].text");
    }

    private ResultActions call(HttpMethod method, String path, UUID user, String role,
                                                                    UUID clinicId) throws Exception {
        return mvc.perform(request(method, "/api/v1/notifications" + path).with(jwt()
                .jwt(token -> token.subject(user.toString()).claim("clinicId", clinicId.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private void waitForAlerts(int expected) throws InterruptedException {
        Instant end = Instant.now().plus(Duration.ofSeconds(20));
        while (count() != expected && Instant.now().isBefore(end)) {
            Thread.sleep(100);
        }
        assertThat(count()).isEqualTo(expected);
    }

    private int count() {
        return jdbc.queryForObject("SELECT count(*) FROM notifications WHERE clinic_id = ?", Integer.class, clinic);
    }

    private int countAll() {
        return jdbc.queryForObject("SELECT count(*) FROM notifications", Integer.class);
    }

    private Long deadLetters() throws Exception {
        try (var admin = AdminClient.create(
                Map.of("bootstrap.servers", broker.getBrokersAsString()))) {
            var partition = new TopicPartition("appointment.events-dlt", 0);
            return admin.listOffsets(Map.of(partition, OffsetSpec.latest()))
                    .partitionResult(partition).get().offset();
        }
    }

    private static UUID id(String end) {
        return UUID.fromString("00000000-0000-0000-0000-0000000000" + end);
    }
}
