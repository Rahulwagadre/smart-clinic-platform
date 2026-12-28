package com.smartclinic.scheduling.dto;

import com.smartclinic.scheduling.entity.Appointment;
import com.smartclinic.scheduling.entity.AppointmentStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record AppointmentResponse(UUID id, LocalDate date, LocalTime startTime, LocalTime endTime,
                                  AppointmentStatus status, String reason, BigDecimal consultationFee,
                                  UUID doctorId, String doctorName,
                                  UUID patientId, String patientName, String patientPhone) {

    public static AppointmentResponse from(Appointment a) {
        return new AppointmentResponse(a.getId(), a.getAppointmentDate(), a.getStartTime(), a.getEndTime(),
                a.getStatus(), a.getReason(), a.getConsultationFee(),
                a.getDoctor().getId(), a.getDoctor().getName(),
                a.getPatient().getId(), a.getPatient().getName(), a.getPatient().getPhone());
    }
}
