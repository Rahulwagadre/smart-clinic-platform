package com.smartclinic.scheduling.messaging;

import com.smartclinic.common.messaging.EventReceiver;
import com.smartclinic.common.messaging.IncomingEvent;
import com.smartclinic.scheduling.event.PatientSaved;
import com.smartclinic.scheduling.event.StaffCreated;
import com.smartclinic.scheduling.event.StaffUpdated;
import com.smartclinic.scheduling.event.VisitCompleted;
import com.smartclinic.scheduling.service.AppointmentService;
import com.smartclinic.scheduling.service.DoctorService;
import com.smartclinic.scheduling.service.PatientRefService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class SchedulingListener {

    private final EventReceiver receiver;
    private final DoctorService doctorService;
    private final PatientRefService patientRefService;
    private final AppointmentService appointmentService;
    private final JsonMapper json;

    public SchedulingListener(EventReceiver receiver, DoctorService doctorService,
                              PatientRefService patientRefService, AppointmentService appointmentService, JsonMapper json) {
        this.receiver = receiver;
        this.doctorService = doctorService;
        this.patientRefService = patientRefService;
        this.appointmentService = appointmentService;
        this.json = json;
    }

    @KafkaListener(topics = {"patient.events", "identity.events"})
    public void on(ConsumerRecord<String, String> message) {
        receiver.receive(message, this::handle);
    }

    private void handle(IncomingEvent event) {
        switch (event.type()) {
            case "StaffCreated" -> doctorService.on(json.readValue(event.payload(), StaffCreated.class));
            case "StaffUpdated" -> doctorService.on(json.readValue(event.payload(), StaffUpdated.class));
            case "PatientSaved" -> patientRefService.save(json.readValue(event.payload(), PatientSaved.class));
            case "VisitCompleted" ->
                    appointmentService.complete(json.readValue(event.payload(), VisitCompleted.class).appointmentId());
            default -> {
                // Meant for other services.
            }
        }
    }
}
