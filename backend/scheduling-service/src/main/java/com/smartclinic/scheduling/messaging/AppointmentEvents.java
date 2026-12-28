package com.smartclinic.scheduling.messaging;

import com.smartclinic.common.messaging.Outbox;
import com.smartclinic.scheduling.event.AppointmentBooked;
import com.smartclinic.scheduling.event.AppointmentCancelled;
import com.smartclinic.scheduling.event.AppointmentCheckedIn;
import com.smartclinic.scheduling.event.AppointmentCompleted;
import com.smartclinic.scheduling.event.AppointmentMoved;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Passes the events that other services need to the outbox. */
@Component
public class AppointmentEvents {

    private static final String TOPIC = "appointment.events";

    private final Outbox outbox;

    public AppointmentEvents(Outbox outbox) {
        this.outbox = outbox;
    }

    @EventListener
    public void on(AppointmentBooked event) {
        outbox.save(TOPIC, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentMoved event) {
        outbox.save(TOPIC, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentCancelled event) {
        outbox.save(TOPIC, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentCheckedIn event) {
        outbox.save(TOPIC, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentCompleted event) {
        outbox.save(TOPIC, event.appointmentId(), event.clinicId(), event);
    }
}
