package com.smartclinic.notification.dto;

import com.smartclinic.notification.entity.Notification;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NotificationsResponse(long unread, List<Item> items) {

    public record Item(UUID id, String text, String link, Instant createdAt, boolean read) {

        public static Item from(Notification n) {
            return new Item(n.getId(), n.getText(), n.getLink(), n.getCreatedAt(), n.getReadAt() != null);
        }
    }
}
