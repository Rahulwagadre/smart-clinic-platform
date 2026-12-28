package com.smartclinic.notification.event;

import java.util.UUID;

public record AppointmentCheckedIn(UUID doctorUserId, String patientName) {
}
