package com.smartclinic.common.messaging;

import com.smartclinic.common.web.RequestIdFilter;
import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import java.util.UUID;

/**
 * Saves events for other services in the same transaction as the change itself. If that transaction fails, the
 * event disappears with it. If Kafka is down, the event waits here. {@link OutboxPublisher} sends it.
 */
@Component
public class Outbox {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public Outbox(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** Kafka keeps events with the same topic and key in order. The class name of the event is its type. */
    public void save(String topic, UUID key, UUID clinicId, Object event) {
        jdbc.sql("""
                        INSERT INTO outbox_events (topic, event_type, event_key, clinic_id, payload, request_id)
                        VALUES (:topic, :type, :key, :clinicId, :payload, :requestId)""")
                .param("topic", topic)
                .param("type", event.getClass().getSimpleName())
                .param("key", key)
                .param("clinicId", clinicId)
                .param("payload", json.writeValueAsString(event))
                .param("requestId", MDC.get(RequestIdFilter.KEY))
                .update();
    }
}
