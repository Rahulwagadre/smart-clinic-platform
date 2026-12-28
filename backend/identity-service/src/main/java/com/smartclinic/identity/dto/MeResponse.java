package com.smartclinic.identity.dto;

import com.smartclinic.common.security.Role;
import com.smartclinic.identity.entity.User;
import java.util.UUID;

public record MeResponse(UUID userId, String name, String email, Role role, UUID clinicId, String clinicName,
                         boolean mustChangePassword, boolean demo) {

    public static MeResponse from(User user) {
        return new MeResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(),
                user.getClinic().getId(), user.getClinic().getName(), user.isMustChangePassword(), user.isDemo());
    }
}
