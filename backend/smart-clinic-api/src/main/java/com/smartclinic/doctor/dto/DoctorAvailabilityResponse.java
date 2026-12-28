package com.smartclinic.doctor.dto;

import com.smartclinic.doctor.entity.DoctorAvailability;
import java.time.DayOfWeek;
import java.time.LocalTime;

public record DoctorAvailabilityResponse(DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime,
                                         LocalTime breakStart, LocalTime breakEnd) {

    public static DoctorAvailabilityResponse from(DoctorAvailability availability) {
        return new DoctorAvailabilityResponse(availability.getDayOfWeek(), availability.getStartTime(),
                availability.getEndTime(), availability.getBreakStart(), availability.getBreakEnd());
    }
}
