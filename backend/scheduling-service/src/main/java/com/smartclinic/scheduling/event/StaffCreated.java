package com.smartclinic.scheduling.event;

import com.smartclinic.common.security.Role;
import java.util.UUID;

/** From the identity service. Incoming events hold only the fields this service uses. */
public record StaffCreated(UUID userId, String name, Role role) {
}
