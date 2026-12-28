package com.smartclinic.notification.messaging;

import com.smartclinic.common.tenant.TenantContext;
import com.smartclinic.common.web.RequestIdFilter;
import com.smartclinic.notification.service.EventHandler;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

@Component
public class EventListener {

    private final EventHandler handler;

    public EventListener(EventHandler handler) {
        this.handler = handler;
    }

    @KafkaListener(topics = {"appointment.events", "billing.events", "demo.events"})
    void on(ConsumerRecord<String, String> message) {
        UUID clinicId = UUID.fromString(header(message, "clinicId"));
        MDC.put(RequestIdFilter.KEY, header(message, "requestId"));
        try {
            TenantContext.runAs(clinicId, () -> handler.handle(UUID.fromString(header(message, "eventId")),
                    header(message, "eventType"), clinicId, message.value(), Instant.ofEpochMilli(message.timestamp())));
        } finally {
            MDC.remove(RequestIdFilter.KEY);
        }
    }

    private static String header(ConsumerRecord<String, String> message, String name) {
        Header header = message.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
