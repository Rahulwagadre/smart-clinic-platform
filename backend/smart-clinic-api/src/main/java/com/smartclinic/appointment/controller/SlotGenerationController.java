package com.smartclinic.appointment.controller;

import com.smartclinic.appointment.dto.SlotResponse;
import com.smartclinic.appointment.service.SlotGenerationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/slots")
public class SlotGenerationController {

    private final SlotGenerationService service;

    public SlotGenerationController(SlotGenerationService service) {
        this.service = service;
    }

    @GetMapping
    public List<SlotResponse> listSlots(@PathVariable UUID doctorId, @RequestParam LocalDate date) {
        return service.listSlots(doctorId, date);
    }

    @PreAuthorize("hasRole('CLINIC_ADMIN')")
    @PostMapping
    public List<SlotResponse> generateSlots(@PathVariable UUID doctorId, @RequestParam LocalDate date) {
        return service.generateSlots(doctorId, date);
    }
}
