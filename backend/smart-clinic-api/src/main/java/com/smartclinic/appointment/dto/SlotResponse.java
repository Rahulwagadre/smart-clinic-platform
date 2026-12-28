package com.smartclinic.appointment.dto;

import com.smartclinic.appointment.entity.AppointmentSlot;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record SlotResponse(UUID id, LocalDate date, LocalTime startTime, LocalTime endTime, boolean booked) {

    public static SlotResponse from(AppointmentSlot slot) {
        return new SlotResponse(slot.getId(), slot.getSlotDate(), slot.getStartTime(), slot.getEndTime(),
                slot.getBooked());
    }
}
