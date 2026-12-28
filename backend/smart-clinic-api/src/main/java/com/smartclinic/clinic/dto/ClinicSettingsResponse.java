package com.smartclinic.clinic.dto;

import com.smartclinic.clinic.entity.ClinicConfiguration;
import java.time.LocalTime;

public record ClinicSettingsResponse(Integer slotDurationMinutes, Integer bufferTimeMinutes, Integer maxPatientsPerDay,
                                     LocalTime startTime, LocalTime endTime, String workingDays) {

    public static ClinicSettingsResponse from(ClinicConfiguration config) {
        return new ClinicSettingsResponse(config.getSlotDurationMinutes(), config.getBufferTimeMinutes(),
                config.getMaxPatientsPerDay(), config.getStartTime(), config.getEndTime(), config.getWorkingDays());
    }
}
