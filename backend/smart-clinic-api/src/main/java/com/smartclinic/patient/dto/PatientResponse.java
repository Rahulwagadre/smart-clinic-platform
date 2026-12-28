package com.smartclinic.patient.dto;

import com.smartclinic.patient.entity.Gender;
import com.smartclinic.patient.entity.Patient;
import java.time.LocalDate;
import java.util.UUID;

public record PatientResponse(UUID id, String name, String phone, LocalDate dateOfBirth, Gender gender,
                              String allergies) {

    public static PatientResponse from(Patient patient) {
        return new PatientResponse(patient.getId(), patient.getName(), patient.getPhone(), patient.getDateOfBirth(),
                patient.getGender(), patient.getAllergies());
    }
}
