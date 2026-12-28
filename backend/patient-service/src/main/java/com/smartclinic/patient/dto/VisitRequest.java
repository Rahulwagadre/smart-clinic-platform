package com.smartclinic.patient.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record VisitRequest(
        @DecimalMin("80") @DecimalMax("115") @Digits(integer = 3, fraction = 1) BigDecimal temperatureF,
        @Pattern(regexp = "\\d{2,3}/\\d{2,3}", message = "must look like 120/80") String bloodPressure,
        @Min(20) @Max(300) Integer pulse,
        @DecimalMin("0.3") @DecimalMax("500") @Digits(integer = 3, fraction = 1) BigDecimal weightKg,
        @Size(max = 5000) String notes,
        @Size(max = 1000) String diagnosis,
        @NotNull @Size(max = 50) List<@NotNull @Valid PrescriptionItemDto> prescription) {
}
