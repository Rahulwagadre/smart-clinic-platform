package com.smartclinic.scheduling.dto;

import com.smartclinic.scheduling.entity.ClinicSettings;
import java.time.LocalDate;

public record ClinicSettingsResponse(int slotDurationMinutes, int bufferTimeMinutes, String timezone,
                                     LocalDate today, LocalDate lastBookingDate) {

    public static ClinicSettingsResponse from(ClinicSettings settings, LocalDate today, LocalDate lastBookingDate) {
        return new ClinicSettingsResponse(settings.getSlotDurationMinutes(), settings.getBufferTimeMinutes(),
                settings.getTimezone(), today, lastBookingDate);
    }
}
