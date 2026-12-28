package com.smartclinic.scheduling.event;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record AppointmentCheckedIn(UUID appointmentId, UUID clinicId, UUID doctorUserId, String doctorName,
                                   UUID patientId, String patientName, LocalDate date, LocalTime startTime,
                                   String reason) {
}
