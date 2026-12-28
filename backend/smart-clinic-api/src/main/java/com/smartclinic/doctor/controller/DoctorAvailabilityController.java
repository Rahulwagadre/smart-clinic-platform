package com.smartclinic.doctor.controller;

import com.smartclinic.doctor.dto.CreateDoctorAvailabilityRequest;
import com.smartclinic.doctor.dto.DoctorAvailabilityResponse;
import com.smartclinic.doctor.service.DoctorAvailabilityService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/availability")
public class DoctorAvailabilityController {

    private final DoctorAvailabilityService service;

    public DoctorAvailabilityController(DoctorAvailabilityService service) {
        this.service = service;
    }

    @GetMapping
    public List<DoctorAvailabilityResponse> listAvailability(@PathVariable UUID doctorId) {
        return service.listAvailability(doctorId);
    }

    @PreAuthorize("hasRole('CLINIC_ADMIN')")
    @PutMapping
    public DoctorAvailabilityResponse saveAvailability(
            @PathVariable UUID doctorId,
            @Valid @RequestBody CreateDoctorAvailabilityRequest request) {
        return service.saveAvailability(doctorId, request);
    }
}
