package com.smartclinic.identity.dto;

import com.smartclinic.common.security.Role;
import com.smartclinic.identity.entity.User;
import java.util.UUID;

public record DemoAccountResponse(UUID userId, String clinicName, Role role) {

    public static DemoAccountResponse from(User user) {
        return new DemoAccountResponse(user.getId(), user.getClinic().getName(), user.getRole());
    }
}
