package com.smartclinic.patient.dto;

import com.smartclinic.patient.entity.Visit;
import com.smartclinic.patient.entity.VisitStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record VisitResponse(UUID id, LocalDate date, LocalTime startTime, String doctorName, String reason,
                            VisitStatus status, BigDecimal temperatureF, String bloodPressure, Integer pulse,
                            BigDecimal weightKg, String notes, String diagnosis,
                            List<PrescriptionItemDto> prescription, PatientResponse patient) {

    public static VisitResponse from(Visit v) {
        return new VisitResponse(v.getId(), v.getVisitDate(), v.getStartTime(), v.getDoctorName(), v.getReason(),
                v.getStatus(), v.getTemperatureF(), v.getBloodPressure(), v.getPulse(), v.getWeightKg(),
                v.getNotes(), v.getDiagnosis(), v.getPrescription().stream().map(PrescriptionItemDto::from).toList(),
                PatientResponse.from(v.getPatient()));
    }
}
