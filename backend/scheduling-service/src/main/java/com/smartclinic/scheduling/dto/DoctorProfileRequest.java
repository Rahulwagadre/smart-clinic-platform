package com.smartclinic.scheduling.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record DoctorProfileRequest(
        @NotBlank @Size(max = 255) String specialization,
        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal consultationFee) {
}
