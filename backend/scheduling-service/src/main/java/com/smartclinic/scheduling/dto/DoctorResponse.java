package com.smartclinic.scheduling.dto;

import com.smartclinic.scheduling.entity.Doctor;
import java.math.BigDecimal;
import java.util.UUID;

public record DoctorResponse(UUID id, String name, String specialization, BigDecimal consultationFee, boolean active) {

    public static DoctorResponse from(Doctor doctor) {
        return new DoctorResponse(doctor.getId(), doctor.getName(), doctor.getSpecialization(),
                doctor.getConsultationFee(), doctor.isActive());
    }
}
