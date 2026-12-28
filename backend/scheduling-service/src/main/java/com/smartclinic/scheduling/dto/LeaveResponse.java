package com.smartclinic.scheduling.dto;

import com.smartclinic.scheduling.entity.DoctorLeave;
import java.time.LocalDate;
import java.util.UUID;

public record LeaveResponse(UUID id, LocalDate fromDate, LocalDate toDate) {

    public static LeaveResponse from(DoctorLeave leave) {
        return new LeaveResponse(leave.getId(), leave.getFromDate(), leave.getToDate());
    }
}
