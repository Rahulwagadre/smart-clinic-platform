package com.smartclinic.patient.event;

import java.util.UUID;

/** Sent when a patient is added or changed. */
public record PatientSaved(UUID patientId, UUID clinicId, String name, String phone) {
}
