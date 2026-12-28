package com.smartclinic.notification.event;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record AppointmentMoved(UUID oldDoctorUserId, UUID doctorUserId, String patientName, LocalDate date,
                               LocalTime startTime) {
}
