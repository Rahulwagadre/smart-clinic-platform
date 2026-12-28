package com.smartclinic.scheduling.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record RescheduleRequest(@NotNull UUID slotId) {
}
