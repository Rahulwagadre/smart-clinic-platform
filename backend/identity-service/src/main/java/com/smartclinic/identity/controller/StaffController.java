package com.smartclinic.identity.controller;

import com.smartclinic.identity.dto.CreateStaffRequest;
import com.smartclinic.identity.dto.StaffPasswordResponse;
import com.smartclinic.identity.dto.StaffResponse;
import com.smartclinic.identity.dto.UpdateStaffRequest;
import com.smartclinic.identity.service.StaffService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/staff")
@PreAuthorize("hasRole('CLINIC_ADMIN')")
public class StaffController {

    private final StaffService staffService;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    @GetMapping
    public List<StaffResponse> list() {
        return staffService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StaffPasswordResponse create(@Valid @RequestBody CreateStaffRequest request) {
        return staffService.create(request);
    }

    @PatchMapping("/{id}")
    public StaffResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateStaffRequest request) {
        return staffService.update(id, request);
    }

    @PostMapping("/{id}/reset-password")
    public StaffPasswordResponse resetPassword(@PathVariable UUID id) {
        return staffService.resetPassword(id);
    }
}
