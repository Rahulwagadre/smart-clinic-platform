package com.smartclinic.notification.messaging;

import com.smartclinic.common.messaging.EventReceiver;
import com.smartclinic.notification.service.EventHandler;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationListener {

    private final EventReceiver receiver;
    private final EventHandler handler;

    public NotificationListener(EventReceiver receiver, EventHandler handler) {
        this.receiver = receiver;
        this.handler = handler;
    }

    @KafkaListener(topics = {"appointment.events", "billing.events", "demo.events"})
    void on(ConsumerRecord<String, String> message) {
        receiver.receive(message, handler::handle);
    }
}
