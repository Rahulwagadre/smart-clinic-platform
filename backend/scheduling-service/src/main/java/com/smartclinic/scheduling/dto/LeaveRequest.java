package com.smartclinic.scheduling.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record LeaveRequest(@NotNull LocalDate fromDate, @NotNull LocalDate toDate) {
}
