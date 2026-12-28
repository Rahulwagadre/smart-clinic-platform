package com.smartclinic.messaging;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Sends waiting events to Kafka and then deletes them. A crash in between sends an event twice, never zero times,
 * so receivers skip event IDs they already know.
 */
@Component
@ConditionalOnProperty(name = "app.outbox.enabled", matchIfMissing = true)
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int BATCH_SIZE = 100;
    /** Any fixed number. It lets only one copy of the app send at a time, which keeps events in order. */
    private static final long LOCK = 5_201;

    private record OutboxEvent(long id, UUID eventId, String topic, String eventType, UUID eventKey, UUID clinicId,
                               String payload, String requestId, Instant createdAt) {
    }

    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final KafkaTemplate<String, String> kafka;
    private boolean failing;

    public OutboxPublisher(JdbcClient jdbc, TransactionTemplate transaction, KafkaTemplate<String, String> kafka) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${app.outbox.interval:500ms}")
    void publish() {
        try {
            int sent;
            do {
                sent = transaction.execute(status -> publishBatch());
            } while (sent == BATCH_SIZE);
            if (failing && sent > 0) {
                log.info("Kafka is back. Waiting events are being sent.");
                failing = false;
            }
        } catch (RuntimeException e) {
            // Said once, not twice a second. The events stay in the table until Kafka is back.
            if (!failing) {
                log.warn("Events could not be sent and will be tried again: {}", e.toString());
                failing = true;
            }
        }
    }

    private int publishBatch() {
        if (!jdbc.sql("SELECT pg_try_advisory_xact_lock(:lock)").param("lock", LOCK).query(Boolean.class).single()) {
            return 0;
        }
        List<OutboxEvent> events = jdbc.sql("SELECT * FROM outbox_events ORDER BY id LIMIT :size")
                .param("size", BATCH_SIZE).query(OutboxEvent.class).list();
        if (events.isEmpty()) {
            return 0;
        }
        CompletableFuture.allOf(events.stream().map(event -> kafka.send(toRecord(event))).toArray(CompletableFuture[]::new))
                .join();
        jdbc.sql("DELETE FROM outbox_events WHERE id IN (:ids)")
                .param("ids", events.stream().map(OutboxEvent::id).toList()).update();
        return events.size();
    }

    /** The record carries the time of the event itself, not the time of sending. */
    private static ProducerRecord<String, String> toRecord(OutboxEvent event) {
        ProducerRecord<String, String> message = new ProducerRecord<>(event.topic(), null,
                event.createdAt().toEpochMilli(), event.eventKey().toString(), event.payload());
        addHeader(message, "eventId", event.eventId().toString());
        addHeader(message, "eventType", event.eventType());
        addHeader(message, "clinicId", event.clinicId().toString());
        if (event.requestId() != null) {
            addHeader(message, "requestId", event.requestId());
        }
        return message;
    }

    private static void addHeader(ProducerRecord<String, String> message, String name, String value) {
        message.headers().add(name, value.getBytes(StandardCharsets.UTF_8));
    }
}
