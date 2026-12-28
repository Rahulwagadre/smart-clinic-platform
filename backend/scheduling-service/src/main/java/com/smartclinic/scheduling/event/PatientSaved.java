package com.smartclinic.scheduling.event;

import java.util.UUID;

/** From the patient service. Incoming events hold only the fields this module uses. */
public record PatientSaved(UUID patientId, String name, String phone) {
}
