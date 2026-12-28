package com.smartclinic.scheduling.event;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/** {@code doctorUserId} is empty for a doctor without a login, here and in the other appointment events. */
public record AppointmentBooked(UUID appointmentId, UUID clinicId, UUID doctorUserId, String patientName,
                                LocalDate date, LocalTime startTime) {
}
