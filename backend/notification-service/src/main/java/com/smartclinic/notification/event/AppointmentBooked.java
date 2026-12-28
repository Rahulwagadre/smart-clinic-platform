package com.smartclinic.notification.event;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/** Events hold only the fields this service uses. Other fields in the message are ignored. */
public record AppointmentBooked(UUID doctorUserId, String patientName, LocalDate date, LocalTime startTime) {
}
