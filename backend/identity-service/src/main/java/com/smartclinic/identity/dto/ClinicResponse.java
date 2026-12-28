package com.smartclinic.identity.dto;

import com.smartclinic.identity.entity.Clinic;
import java.util.UUID;

public record ClinicResponse(UUID id, String name, String email, String phone) {

    public static ClinicResponse from(Clinic clinic) {
        return new ClinicResponse(clinic.getId(), clinic.getName(), clinic.getEmail(), clinic.getPhone());
    }
}
