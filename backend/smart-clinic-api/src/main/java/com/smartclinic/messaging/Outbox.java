package com.smartclinic.messaging;

import com.smartclinic.billing.event.InvoicePaid;
import com.smartclinic.common.web.RequestIdFilter;
import com.smartclinic.scheduling.event.AppointmentBooked;
import com.smartclinic.scheduling.event.AppointmentCancelled;
import com.smartclinic.scheduling.event.AppointmentCheckedIn;
import com.smartclinic.scheduling.event.AppointmentCompleted;
import com.smartclinic.scheduling.event.AppointmentMoved;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.MDC;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import java.util.UUID;

/**
 * Saves events for other services in the same transaction as the change itself. If that transaction fails, the
 * event disappears with it. If Kafka is down, the event waits here. {@link OutboxPublisher} sends it.
 */
@Component
public class Outbox {

    static final String APPOINTMENTS = "appointment.events";
    static final String BILLING = "billing.events";

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public Outbox(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @EventListener
    public void on(AppointmentBooked event) {
        save(APPOINTMENTS, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentMoved event) {
        save(APPOINTMENTS, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentCancelled event) {
        save(APPOINTMENTS, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentCheckedIn event) {
        save(APPOINTMENTS, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentCompleted event) {
        save(APPOINTMENTS, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(InvoicePaid event) {
        save(BILLING, event.invoiceId(), event.clinicId(), event);
    }

    /** Kafka keeps events with the same key in order. */
    private void save(String topic, UUID key, UUID clinicId, Object event) {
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
