package com.smartclinic.scheduling.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

public record AvailabilityRequest(
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        LocalTime breakStart,
        LocalTime breakEnd) {
}
