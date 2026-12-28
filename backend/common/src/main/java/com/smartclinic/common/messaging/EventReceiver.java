package com.smartclinic.common.messaging;

import com.smartclinic.common.tenant.TenantContext;
import com.smartclinic.common.web.RequestIdFilter;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Runs the work for one Kafka message for the right clinic. The work and the note that the event was handled are
 * saved together or not at all, so an event that arrives twice has one effect.
 */
@Component
public class EventReceiver {

    private final ProcessedEvents processedEvents;
    private final TransactionTemplate transaction;

    public EventReceiver(ProcessedEvents processedEvents, TransactionTemplate transaction) {
        this.processedEvents = processedEvents;
        this.transaction = transaction;
    }

    public void receive(ConsumerRecord<String, String> message, Consumer<IncomingEvent> work) {
        IncomingEvent event = new IncomingEvent(UUID.fromString(header(message, "eventId")), header(message, "eventType"),
                UUID.fromString(header(message, "clinicId")), message.value(), Instant.ofEpochMilli(message.timestamp()));
        MDC.put(RequestIdFilter.KEY, header(message, "requestId"));
        try {
            TenantContext.runAs(event.clinicId(), () -> transaction.executeWithoutResult(status -> {
                if (processedEvents.add(event.id())) {
                    work.accept(event);
                }
            }));
        } finally {
            MDC.remove(RequestIdFilter.KEY);
        }
    }

    private static String header(ConsumerRecord<String, String> message, String name) {
        Header header = message.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
