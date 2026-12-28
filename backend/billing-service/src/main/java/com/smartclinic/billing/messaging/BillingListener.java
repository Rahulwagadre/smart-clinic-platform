package com.smartclinic.billing.messaging;

import com.smartclinic.billing.service.BillingEventHandler;
import com.smartclinic.common.messaging.EventReceiver;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class BillingListener {

    private final EventReceiver receiver;
    private final BillingEventHandler handler;

    public BillingListener(EventReceiver receiver, BillingEventHandler handler) {
        this.receiver = receiver;
        this.handler = handler;
    }

    @KafkaListener(topics = {"patient.events", "appointment.events", "demo.events"})
    void on(ConsumerRecord<String, String> message) {
        receiver.receive(message, handler::handle);
    }
}
