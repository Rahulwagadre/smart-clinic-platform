package com.smartclinic.scheduling.event;

import java.util.UUID;

/** From the identity service. */
public record StaffUpdated(UUID userId, String name, boolean active) {
}
