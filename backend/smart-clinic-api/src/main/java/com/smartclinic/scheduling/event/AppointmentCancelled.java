package com.smartclinic.scheduling.event;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record AppointmentCancelled(UUID appointmentId, UUID clinicId, UUID doctorUserId, String patientName,
                                   LocalDate date, LocalTime startTime) {
}
