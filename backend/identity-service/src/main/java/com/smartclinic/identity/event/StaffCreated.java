package com.smartclinic.identity.event;

import com.smartclinic.common.security.Role;
import java.util.UUID;

public record StaffCreated(UUID userId, UUID clinicId, String name, Role role) {
}
