package com.smartclinic.scheduling.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ClinicSettingsRequest(
        @NotNull @Min(5) @Max(240) Integer slotDurationMinutes,
        @NotNull @Min(0) @Max(120) Integer bufferTimeMinutes) {
}
