package com.smartclinic.clinic.controller;

import com.smartclinic.clinic.dto.ClinicSettingsResponse;
import com.smartclinic.clinic.dto.CreateClinicConfigurationRequest;
import com.smartclinic.clinic.service.ClinicConfigurationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clinic-settings")
@PreAuthorize("hasRole('CLINIC_ADMIN')")
public class ClinicConfigurationController {

    private final ClinicConfigurationService service;

    public ClinicConfigurationController(ClinicConfigurationService service) {
        this.service = service;
    }

    @GetMapping
    public ClinicSettingsResponse get() {
        return service.get();
    }

    @PutMapping
    public ClinicSettingsResponse save(@Valid @RequestBody CreateClinicConfigurationRequest request) {
        return service.save(request);
    }
}
