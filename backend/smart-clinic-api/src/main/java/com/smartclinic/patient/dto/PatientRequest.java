package com.smartclinic.patient.dto;

import com.smartclinic.patient.entity.Gender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record PatientRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Pattern(regexp = "[0-9+ -]{7,20}", message = "must be a phone number") String phone,
        @PastOrPresent LocalDate dateOfBirth,
        Gender gender,
        @Size(max = 500) String allergies) {
}
