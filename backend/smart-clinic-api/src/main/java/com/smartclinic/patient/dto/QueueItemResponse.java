package com.smartclinic.patient.dto;

import com.smartclinic.patient.entity.Visit;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record QueueItemResponse(UUID visitId, LocalDate date, LocalTime startTime, String reason, String patientName) {

    public static QueueItemResponse from(Visit visit) {
        return new QueueItemResponse(visit.getId(), visit.getVisitDate(), visit.getStartTime(), visit.getReason(),
                visit.getPatient().getName());
    }
}
