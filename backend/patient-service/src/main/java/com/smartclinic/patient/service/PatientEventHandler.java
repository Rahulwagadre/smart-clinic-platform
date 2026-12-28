package com.smartclinic.patient.service;

import com.smartclinic.common.messaging.IncomingEvent;
import com.smartclinic.patient.entity.Patient;
import com.smartclinic.patient.entity.Visit;
import com.smartclinic.patient.event.AppointmentCheckedIn;
import com.smartclinic.patient.event.PatientImported;
import com.smartclinic.patient.event.VisitImported;
import com.smartclinic.patient.repository.ImportRepository;
import com.smartclinic.patient.repository.PatientRepository;
import com.smartclinic.patient.repository.VisitRepository;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/** Reacts to events of other services. {@code EventReceiver} has already opened the transaction. */
@Service
public class PatientEventHandler {

    private final VisitRepository visits;
    private final PatientRepository patients;
    private final ImportRepository imports;
    private final JsonMapper json;

    public PatientEventHandler(VisitRepository visits, PatientRepository patients, ImportRepository imports,
                               JsonMapper json) {
        this.visits = visits;
        this.patients = patients;
        this.imports = imports;
        this.json = json;
    }

    public void handle(IncomingEvent event) {
        switch (event.type()) {
            case "AppointmentCheckedIn" -> openVisit(json.readValue(event.payload(), AppointmentCheckedIn.class));
            case "PatientImported" -> imports.add(event.clinicId(), json.readValue(event.payload(), PatientImported.class));
            case "VisitImported" -> imports.add(event.clinicId(), json.readValue(event.payload(), VisitImported.class));
            case "DemoClinicReset" -> imports.deleteAllOfClinic(event.clinicId());
            default -> {
                // Meant for other services.
            }
        }
    }

    private void openVisit(AppointmentCheckedIn event) {
        // Demo messages from before this service existed name no patient. Kafka can still hold some.
        if (event.patientId() == null || visits.existsByAppointmentId(event.appointmentId())) {
            return;
        }
        // An unknown patient is an error. The event is tried again and then set aside, not dropped.
        Patient patient = patients.findById(event.patientId())
                .orElseThrow(() -> new IllegalStateException("Unknown patient " + event.patientId()));
        visits.save(new Visit(event.appointmentId(), patient, event.doctorUserId(), event.doctorName(), event.date(),
                event.startTime(), event.reason()));
    }
}
