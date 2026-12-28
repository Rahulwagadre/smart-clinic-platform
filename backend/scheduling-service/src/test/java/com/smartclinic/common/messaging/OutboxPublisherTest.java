package com.smartclinic.common.messaging;

import com.smartclinic.scheduling.SchedulingServiceApplication;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SchedulingServiceApplication.class)
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = "outbox.test")
class OutboxPublisherTest {

    @Autowired
    EmbeddedKafkaBroker broker;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    TransactionTemplate transaction;

    private final UUID key = UUID.randomUUID();

    @BeforeEach
    void saveEvents() {
        // Other tests leave events behind, because nothing sends them there.
        jdbc.execute("DELETE FROM outbox_events");
        jdbc.update("""
                INSERT INTO outbox_events (topic, event_type, event_key, clinic_id, payload, request_id, created_at)
                SELECT 'outbox.test', 'Numbered', ?, ?, number::text, 'request-1', '2026-01-07T03:30:00Z'
                FROM generate_series(1, 250) AS number
                """, key, UUID.randomUUID());
    }

    @Test
    void eventsWaitWhileKafkaIsDownAndThenArriveInOrder() {
        publisher("localhost:1").publish();
        assertThat(waiting()).isEqualTo(250);

        publisher(broker.getBrokersAsString()).publish();
        assertThat(waiting()).isZero();

        List<ConsumerRecord<String, String>> messages = receive(250);
        assertThat(messages).extracting(ConsumerRecord::value)
                .containsExactlyElementsOf(numbersTo(250));
        ConsumerRecord<String, String> first = messages.getFirst();
        assertThat(first.key()).isEqualTo(key.toString());
        assertThat(first.timestamp()).isEqualTo(Instant.parse("2026-01-07T03:30:00Z").toEpochMilli());
        assertThat(new String(first.headers().lastHeader("eventType").value())).isEqualTo("Numbered");
        assertThat(new String(first.headers().lastHeader("requestId").value())).isEqualTo("request-1");
    }

    @Test
    void monitoringSeesHowManyEventsWaitAndForHowLong() {
        jdbc.update("UPDATE outbox_events SET created_at = now() - interval '5 minutes' WHERE payload = '1'");
        jdbc.update("UPDATE outbox_events SET created_at = now() WHERE payload <> '1'");
        SimpleMeterRegistry numbers = new SimpleMeterRegistry();
        OutboxMetrics metrics = new OutboxMetrics(JdbcClient.create(jdbc), numbers);

        metrics.measure();
        assertThat(numbers.get("outbox.waiting.events").gauge().value()).isEqualTo(250);
        assertThat(numbers.get("outbox.oldest.event.age").gauge().value()).isBetween(300.0, 330.0);

        jdbc.update("DELETE FROM outbox_events");
        metrics.measure();
        assertThat(numbers.get("outbox.waiting.events").gauge().value()).isZero();
        assertThat(numbers.get("outbox.oldest.event.age").gauge().value()).isZero();
    }

    private OutboxPublisher publisher(String servers) {
        Map<String, Object> settings = Map.of("bootstrap.servers", servers, "max.block.ms", 2000);
        return new OutboxPublisher(JdbcClient.create(jdbc), transaction, new KafkaTemplate<>(
                new DefaultKafkaProducerFactory<>(settings, new StringSerializer(), new StringSerializer())));
    }

    private int waiting() {
        return jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE topic = 'outbox.test'", Integer.class);
    }

    private List<ConsumerRecord<String, String>> receive(int count) {
        Map<String, Object> settings = KafkaTestUtils.consumerProps(broker, "outbox-test", true);
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(
                settings, new StringDeserializer(), new StringDeserializer()).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumer, "outbox.test");
            List<ConsumerRecord<String, String>> messages = new ArrayList<>();
            while (messages.size() < count) {
                KafkaTestUtils.getRecords(consumer).forEach(messages::add);
            }
            return messages;
        }
    }

    private static List<String> numbersTo(int last) {
        return IntStream.rangeClosed(1, last).mapToObj(String::valueOf).toList();
    }
}
