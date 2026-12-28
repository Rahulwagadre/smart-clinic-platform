package com.smartclinic.doctor.dto;

import com.smartclinic.doctor.entity.Doctor;
import java.util.UUID;

public record DoctorResponse(UUID id, String name, String email, String phone, String specialization, boolean active) {

    public static DoctorResponse from(Doctor doctor) {
        return new DoctorResponse(doctor.getId(), doctor.getName(), doctor.getEmail(), doctor.getPhone(),
                doctor.getSpecialization(), doctor.getActive());
    }
}
