package com.smartclinic.patient.event;

import com.smartclinic.patient.entity.Gender;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A patient with all details, from the time before this service existed or from the demo data. */
public record PatientImported(UUID id, String name, String phone, LocalDate dateOfBirth, Gender gender,
                              String allergies, UUID createdBy, Instant createdAt) {
}
