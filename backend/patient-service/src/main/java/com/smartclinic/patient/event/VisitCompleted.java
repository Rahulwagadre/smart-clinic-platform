package com.smartclinic.patient.event;

import java.util.UUID;

public record VisitCompleted(UUID visitId, UUID clinicId, UUID appointmentId) {
}
