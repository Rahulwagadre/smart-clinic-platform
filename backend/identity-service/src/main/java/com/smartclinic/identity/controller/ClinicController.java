package com.smartclinic.identity.controller;

import com.smartclinic.identity.dto.ClinicResponse;
import com.smartclinic.identity.dto.CreateClinicRequest;
import com.smartclinic.identity.service.ClinicService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clinics")
public class ClinicController {

    private final ClinicService clinicService;

    public ClinicController(ClinicService clinicService) {
        this.clinicService = clinicService;
    }

    /** Public: this is how a new clinic signs up. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClinicResponse createClinic(@Valid @RequestBody CreateClinicRequest request) {
        return clinicService.createClinic(request);
    }
}
