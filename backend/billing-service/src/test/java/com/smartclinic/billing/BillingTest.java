package com.smartclinic.billing;

import com.jayway.jsonpath.JsonPath;
import com.smartclinic.billing.repository.InvoiceRepository;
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
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real Kafka and a real database. Events start from the examples in backend/event-contracts. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = {"patient.events", "appointment.events", "demo.events", "billing.events"})
class BillingTest {

    private static final Instant TIME = Instant.parse("2026-01-07T03:30:00Z");
    private static final String CONTRACT_APPOINTMENT = "00000000-0000-0000-0000-0000000000a1";
    private static final String CONTRACT_PATIENT = "00000000-0000-0000-0000-0000000000b1";

    @Autowired
    MockMvc mvc;
    @Autowired
    KafkaTemplate<String, String> kafka;
    @Autowired
    EmbeddedKafkaBroker broker;
    @Autowired
    InvoiceRepository repository;
    @Autowired
    JdbcTemplate jdbc;

    private final UUID clinic = UUID.randomUUID();
    private final UUID patient = UUID.randomUUID();

    @Test
    void aCompletedAppointmentBecomesADraftInvoice() throws Exception {
        String invoice = newInvoice();

        get(invoice)
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.patientName").value("Asha"))
                .andExpect(jsonPath("$.patientPhone").value("9000000002"))
                .andExpect(jsonPath("$.items[0].description").value("Consultation with Dr Rao"))
                .andExpect(jsonPath("$.total").value(500.5));
    }

    @Test
    void theSameEventTwiceGivesOneInvoice() throws Exception {
        UUID eventId = UUID.randomUUID();
        String payload = completed(UUID.randomUUID());
        send("appointment.events", "AppointmentCompleted", eventId, payload);
        send("appointment.events", "AppointmentCompleted", eventId, payload);
        send("appointment.events", "AppointmentCompleted", UUID.randomUUID(), completed(UUID.randomUUID()));

        waitForInvoices(2);
        List<Integer> numbers = read(get("/invoices"), "$.items[*].number");
        assertThat(numbers).containsExactly(2, 1);
    }

    @Test
    void aCorrectedNameWinsWheneverItArrives() throws Exception {
        String invoice = newInvoice();
        send("patient.events", "PatientSaved", UUID.randomUUID(), contract("PatientSaved")
                .replace(CONTRACT_PATIENT, patient.toString()).replace("Asha", "Asha Patil"));
        waitUntil(() -> "Asha Patil".equals(read(get(invoice), "$.patientName")));

        // Sent before the correction, but arrives after it.
        send("appointment.events", "AppointmentCompleted", UUID.randomUUID(), completed(UUID.randomUUID()));
        waitForInvoices(2);
        get(invoice).andExpect(jsonPath("$.patientName").value("Asha Patil"));
    }

    @Test
    void extraLinesChangeTheTotalUntilItIsPaid() throws Exception {
        String invoice = newInvoice();
        addItem(invoice, "Dressing", "150.50").andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(651.0));
        String dressing = read(addItem(invoice, "Injection", "100"), "$.items[1].id");
        removeItem(invoice, dressing).andExpect(jsonPath("$.total").value(600.5));

        String fee = read(get(invoice), "$.items[0].id");
        removeItem(invoice, fee).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FEE_IS_FIXED"));

        pay(invoice, "500.50").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("AMOUNT_CHANGED"));
        pay(invoice, "600.50").andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paymentMethod").value("UPI"));
        addItem(invoice, "Late", "10").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVOICE_PAID"));
    }

    @Test
    void twentyPaymentsAtOnceAreRecordedAndAnnouncedOnce() throws Exception {
        String invoice = newInvoice();

        List<Integer> statuses = inParallel(20, () -> pay(invoice, "500.50").andReturn().getResponse().getStatus());

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(19);
        assertAnnounced("billing.events", "InvoiceDrafted", "InvoicePaid");
    }

    @Test
    void listCanShowOnlyUnpaidInvoices() throws Exception {
        pay(newInvoice(), "500.50").andExpect(status().isCreated());

        get("/invoices?status=DRAFT").andExpect(jsonPath("$.total").value(0));
        get("/invoices?status=PAID").andExpect(jsonPath("$.items[0].patientName").value("Asha"));
    }

    @Test
    void invoicesStayInTheirClinic() throws Exception {
        String invoice = newInvoice();
        String item = read(get(invoice), "$.items[0].id");
        UUID other = UUID.randomUUID();

        call(HttpMethod.GET, "/invoices", "CLINIC_ADMIN", other, null).andExpect(jsonPath("$.total").value(0));
        call(HttpMethod.GET, invoice, "CLINIC_ADMIN", other, null).andExpect(status().isNotFound());
        call(HttpMethod.POST, invoice + "/items", "CLINIC_ADMIN", other, "{\"description\": \"X\", \"amount\": 1}")
                .andExpect(status().isNotFound());
        call(HttpMethod.DELETE, invoice + "/items/" + item, "CLINIC_ADMIN", other, null).andExpect(status().isNotFound());
        call(HttpMethod.POST, invoice + "/payments", "CLINIC_ADMIN", other, "{\"method\": \"CASH\", \"amount\": 500.50}")
                .andExpect(status().isNotFound());

        pay(invoice, "500.50").andExpect(status().isCreated());
        String month = "/invoices/summary?timezone=Asia/Kolkata&month=" + YearMonth.now(ZoneId.of("Asia/Kolkata"));
        get(month).andExpect(jsonPath("$.revenue").value(500.5));
        call(HttpMethod.GET, month, "CLINIC_ADMIN", other, null).andExpect(jsonPath("$.revenue").value(0));
        assertThat(repository.findAll()).as("without a login").isEmpty();
    }

    @Test
    void doctorsCannotOpenBillingAndOnlyAdminsSeeTotals() throws Exception {
        String invoice = newInvoice();
        String summary = "/invoices/summary?month=2020-01&timezone=Asia/Kolkata";

        for (String path : List.of("/invoices", invoice, summary)) {
            call(HttpMethod.GET, path, "DOCTOR", clinic, null).andExpect(status().isForbidden());
        }
        call(HttpMethod.GET, invoice, "RECEPTIONIST", clinic, null).andExpect(status().isOk());
        call(HttpMethod.GET, summary, "RECEPTIONIST", clinic, null).andExpect(status().isForbidden());
        get(summary).andExpect(jsonPath("$.revenue").value(0));
        get("/invoices/summary?month=now&timezone=Mars").andExpect(status().isBadRequest());
        mvc.perform(request(HttpMethod.GET, "/api/v1/invoices")).andExpect(status().isUnauthorized());
    }

    @Test
    void aDemoClinicIsEmptiedAndFilledAgain() throws Exception {
        newInvoice();

        send("demo.events", "DemoClinicReset", UUID.randomUUID(), "{}");
        send("demo.events", "DemoInvoice", UUID.randomUUID(), contract("DemoInvoice")
                .replace(CONTRACT_APPOINTMENT, UUID.randomUUID().toString()).replace(CONTRACT_PATIENT, patient.toString()));

        waitUntil(() -> List.of("PAID").equals(read(get("/invoices"), "$.items[*].status")));
        get("/invoices").andExpect(jsonPath("$.items[0].number").value(1)).andExpect(jsonPath("$.items[0].total").value(750.5));
        get("/invoices/summary?month=2026-01&timezone=Asia/Kolkata").andExpect(jsonPath("$.revenue").value(750.5));
        // The alert follows in the same topic, behind the reset.
        assertAnnounced("demo.events", "DemoClinicReset", "DemoInvoice", "InvoicePaid");
    }

    private String newInvoice() throws Exception {
        send("appointment.events", "AppointmentCompleted", UUID.randomUUID(), completed(UUID.randomUUID()));
        waitForInvoices(1);
        return "/invoices/" + read(get("/invoices"), "$.items[0].id");
    }

    private String completed(UUID appointmentId) throws Exception {
        return contract("AppointmentCompleted").replace(CONTRACT_APPOINTMENT, appointmentId.toString())
                .replace(CONTRACT_PATIENT, patient.toString());
    }

    private static String contract(String type) throws Exception {
        return Files.readString(Path.of("../event-contracts", type + ".json"));
    }

    private void send(String topic, String type, UUID eventId, String payload) {
        ProducerRecord<String, String> message = new ProducerRecord<>(topic, null, TIME.toEpochMilli(), clinic.toString(), payload);
        message.headers().add("eventId", eventId.toString().getBytes());
        message.headers().add("eventType", type.getBytes());
        message.headers().add("clinicId", clinic.toString().getBytes());
        kafka.send(message).join();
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

    private void waitForInvoices(int expected) throws Exception {
        waitUntil(() -> jdbc.queryForObject("SELECT count(*) FROM invoices WHERE clinic_id = ?", Integer.class, clinic) == expected);
    }

    private static void waitUntil(Callable<Boolean> condition) throws Exception {
        Instant end = Instant.now().plus(Duration.ofSeconds(20));
        while (!condition.call()) {
            assertThat(Instant.now()).as("gave up waiting").isBefore(end);
            Thread.sleep(100);
        }
    }

    private ResultActions get(String path) throws Exception {
        return call(HttpMethod.GET, path, "CLINIC_ADMIN", clinic, null);
    }

    private ResultActions addItem(String invoice, String description, String amount) throws Exception {
        return call(HttpMethod.POST, invoice + "/items", "RECEPTIONIST", clinic, """
                {"description": "%s", "amount": %s}
                """.formatted(description, amount));
    }

    private ResultActions removeItem(String invoice, String itemId) throws Exception {
        return call(HttpMethod.DELETE, invoice + "/items/" + itemId, "RECEPTIONIST", clinic, null);
    }

    private ResultActions pay(String invoice, String amount) throws Exception {
        return call(HttpMethod.POST, invoice + "/payments", "RECEPTIONIST", clinic, """
                {"method": "UPI", "amount": %s}
                """.formatted(amount));
    }

    private ResultActions call(HttpMethod method, String path, String role, UUID clinicId, String body) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, "/api/v1" + path).with(jwt()
                .jwt(token -> token.subject(UUID.randomUUID().toString()).claim("clinicId", clinicId.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role)));
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(builder);
    }

    private static <T> T read(ResultActions result, String jsonPath) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), jsonPath);
    }

    /** Starts all calls together and waits for every answer. */
    private static <T> List<T> inParallel(int times, Callable<T> call) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(times)) {
            List<T> results = new ArrayList<>();
            for (Future<T> future : executor.invokeAll(Collections.nCopies(times, call))) {
                results.add(future.get());
            }
            return results;
        }
    }
}
