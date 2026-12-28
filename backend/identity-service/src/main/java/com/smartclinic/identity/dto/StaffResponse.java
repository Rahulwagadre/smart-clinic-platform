package com.smartclinic.identity.dto;

import com.smartclinic.common.security.Role;
import com.smartclinic.identity.entity.User;
import java.util.UUID;

public record StaffResponse(UUID id, String name, String email, Role role, boolean active) {

    public static StaffResponse from(User user) {
        return new StaffResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(), user.isActive());
    }
}
