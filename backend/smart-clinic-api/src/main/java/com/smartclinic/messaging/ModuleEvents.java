package com.smartclinic.messaging;

import com.smartclinic.common.messaging.Outbox;
import com.smartclinic.patient.event.PatientSaved;
import com.smartclinic.scheduling.event.AppointmentBooked;
import com.smartclinic.scheduling.event.AppointmentCancelled;
import com.smartclinic.scheduling.event.AppointmentCheckedIn;
import com.smartclinic.scheduling.event.AppointmentCompleted;
import com.smartclinic.scheduling.event.AppointmentMoved;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Passes the events that other services need from the modules of this app to the outbox. */
@Component
public class ModuleEvents {

    private static final String APPOINTMENTS = "appointment.events";
    private static final String PATIENTS = "patient.events";

    private final Outbox outbox;

    public ModuleEvents(Outbox outbox) {
        this.outbox = outbox;
    }

    @EventListener
    public void on(AppointmentBooked event) {
        outbox.save(APPOINTMENTS, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentMoved event) {
        outbox.save(APPOINTMENTS, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentCancelled event) {
        outbox.save(APPOINTMENTS, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentCheckedIn event) {
        outbox.save(APPOINTMENTS, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(AppointmentCompleted event) {
        outbox.save(APPOINTMENTS, event.appointmentId(), event.clinicId(), event);
    }

    @EventListener
    public void on(PatientSaved event) {
        outbox.save(PATIENTS, event.patientId(), event.clinicId(), event);
    }
}
