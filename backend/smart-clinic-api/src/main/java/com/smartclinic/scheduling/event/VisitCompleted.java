package com.smartclinic.scheduling.event;

import java.util.UUID;

/** From the patient service. */
public record VisitCompleted(UUID appointmentId) {
}
