package com.smartclinic.patient.event;

import com.smartclinic.patient.dto.PrescriptionItemDto;
import com.smartclinic.patient.entity.VisitStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** A visit with all details. It comes from the same places as {@link PatientImported}. */
public record VisitImported(UUID id, UUID appointmentId, UUID patientId, UUID doctorUserId, String doctorName,
                            LocalDate date, LocalTime startTime, String reason, BigDecimal temperatureF,
                            String bloodPressure, Integer pulse, BigDecimal weightKg, String notes, String diagnosis,
                            VisitStatus status, Instant createdAt, List<PrescriptionItemDto> prescription) {
}
