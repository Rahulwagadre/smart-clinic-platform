package com.smartclinic.patient.dto;

import com.smartclinic.patient.entity.PrescriptionItem;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PrescriptionItemDto(
        @NotBlank @Size(max = 255) String medicine,
        @Size(max = 100) String dose,
        @Size(max = 100) String frequency,
        @Min(1) @Max(365) Integer days,
        @Size(max = 255) String instructions) {

    static PrescriptionItemDto from(PrescriptionItem item) {
        return new PrescriptionItemDto(item.getMedicine(), item.getDose(), item.getFrequency(), item.getDays(),
                item.getInstructions());
    }
}
