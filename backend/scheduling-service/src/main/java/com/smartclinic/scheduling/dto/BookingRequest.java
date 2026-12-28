package com.smartclinic.scheduling.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record BookingRequest(@NotNull UUID slotId, @NotNull UUID patientId, @Size(max = 500) String reason) {
}
