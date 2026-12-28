package com.smartclinic.scheduling.controller;

import com.smartclinic.scheduling.dto.ClinicSettingsRequest;
import com.smartclinic.scheduling.dto.ClinicSettingsResponse;
import com.smartclinic.scheduling.service.ClinicSettingsService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clinic-settings")
public class ClinicSettingsController {

    private final ClinicSettingsService service;

    public ClinicSettingsController(ClinicSettingsService service) {
        this.service = service;
    }

    /** Open to all roles, because every screen needs to know the clinic's "today". */
    @GetMapping
    public ClinicSettingsResponse get() {
        return service.get();
    }

    @PreAuthorize("hasRole('CLINIC_ADMIN')")
    @PutMapping
    public ClinicSettingsResponse save(@Valid @RequestBody ClinicSettingsRequest request) {
        return service.save(request);
    }
}
