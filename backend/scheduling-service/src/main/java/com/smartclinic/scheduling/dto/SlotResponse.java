package com.smartclinic.scheduling.dto;

import java.time.LocalTime;
import java.util.UUID;

/** {@code available} is false when the slot is booked or its time has passed. */
public record SlotResponse(UUID id, LocalTime startTime, LocalTime endTime, boolean available) {
}
