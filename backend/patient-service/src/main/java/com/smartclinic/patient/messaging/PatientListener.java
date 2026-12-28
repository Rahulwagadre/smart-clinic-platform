package com.smartclinic.patient.messaging;

import com.smartclinic.common.messaging.EventReceiver;
import com.smartclinic.patient.service.PatientEventHandler;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PatientListener {

    private final EventReceiver receiver;
    private final PatientEventHandler handler;

    public PatientListener(EventReceiver receiver, PatientEventHandler handler) {
        this.receiver = receiver;
        this.handler = handler;
    }

    /** "patient.import" brings the patients and visits that were in the main database before the split. */
    @KafkaListener(topics = {"patient.import", "appointment.events", "demo.events"})
    void on(ConsumerRecord<String, String> message) {
        receiver.receive(message, handler::handle);
    }
}
