package com.smartclinic.scheduling.controller;

import com.smartclinic.scheduling.dto.AppointmentResponse;
import com.smartclinic.scheduling.dto.BookingRequest;
import com.smartclinic.scheduling.dto.RescheduleRequest;
import com.smartclinic.scheduling.entity.AppointmentStatus;
import com.smartclinic.scheduling.service.AppointmentService;
import com.smartclinic.scheduling.service.PatientRefService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/appointments")
@PreAuthorize("hasAnyRole('CLINIC_ADMIN', 'RECEPTIONIST')")
public class AppointmentController {

    private final AppointmentService service;
    private final PatientRefService patientRefService;

    public AppointmentController(AppointmentService service, PatientRefService patientRefService) {
        this.service = service;
        this.patientRefService = patientRefService;
    }

    @PreAuthorize("hasAnyRole('CLINIC_ADMIN', 'RECEPTIONIST', 'DOCTOR')")
    @GetMapping
    public List<AppointmentResponse> listDay(@RequestParam LocalDate date,
                                             @RequestParam(required = false) UUID doctorId) {
        return service.listDay(date, doctorId);
    }

    @PreAuthorize("hasRole('CLINIC_ADMIN')")
    @GetMapping("/summary")
    public Map<AppointmentStatus, Long> summary(@RequestParam LocalDate date) {
        return service.countByStatus(date);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse book(@Valid @RequestBody BookingRequest request) {
        // Before the booking starts, because no database connection should wait for another service.
        patientRefService.ensureKnown(request.patientId());
        return service.book(request);
    }

    @PostMapping("/{id}/reschedule")
    public AppointmentResponse reschedule(@PathVariable UUID id, @Valid @RequestBody RescheduleRequest request) {
        return service.reschedule(id, request.slotId());
    }

    @PostMapping("/{id}/cancel")
    public AppointmentResponse cancel(@PathVariable UUID id) {
        return service.cancel(id);
    }

    @PostMapping("/{id}/check-in")
    public AppointmentResponse checkIn(@PathVariable UUID id) {
        return service.checkIn(id);
    }

    @PostMapping("/{id}/no-show")
    public AppointmentResponse markNoShow(@PathVariable UUID id) {
        return service.markNoShow(id);
    }
}
