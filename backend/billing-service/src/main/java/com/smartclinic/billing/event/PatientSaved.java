package com.smartclinic.billing.event;

import java.util.UUID;

public record PatientSaved(UUID patientId, String name, String phone) {
}
