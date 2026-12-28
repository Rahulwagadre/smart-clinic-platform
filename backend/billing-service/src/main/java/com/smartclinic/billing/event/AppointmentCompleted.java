package com.smartclinic.billing.event;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Incoming events hold only the fields this service uses. Other fields in the message are ignored. */
public record AppointmentCompleted(UUID appointmentId, UUID patientId, String patientName, String patientPhone,
                                   String doctorName, LocalDate date, BigDecimal consultationFee) {
}
