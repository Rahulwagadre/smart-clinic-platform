package com.smartclinic.scheduling.event;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record AppointmentCompleted(UUID appointmentId, UUID clinicId, UUID patientId, String patientName,
                                   String patientPhone, String doctorName, LocalDate date, BigDecimal consultationFee) {
}
