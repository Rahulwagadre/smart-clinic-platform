package com.smartclinic.user.dto;

import com.smartclinic.common.security.Role;
import com.smartclinic.user.entity.User;
import java.util.UUID;

public record MeResponse(UUID userId, String name, String email, Role role, UUID clinicId, String clinicName) {

    public static MeResponse from(User user) {
        return new MeResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(),
                user.getClinic().getId(), user.getClinic().getName());
    }
}
