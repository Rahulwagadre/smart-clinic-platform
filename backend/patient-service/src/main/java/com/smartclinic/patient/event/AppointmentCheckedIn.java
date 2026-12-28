package com.smartclinic.patient.event;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/** Incoming events hold only the fields this service uses. Other fields in the message are ignored. */
public record AppointmentCheckedIn(UUID appointmentId, UUID doctorUserId, String doctorName, UUID patientId,
                                   LocalDate date, LocalTime startTime, String reason) {
}
