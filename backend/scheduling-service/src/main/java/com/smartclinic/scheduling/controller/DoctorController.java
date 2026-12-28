package com.smartclinic.scheduling.controller;

import com.smartclinic.scheduling.dto.AvailabilityRequest;
import com.smartclinic.scheduling.dto.DoctorAvailabilityResponse;
import com.smartclinic.scheduling.dto.DoctorProfileRequest;
import com.smartclinic.scheduling.dto.DoctorResponse;
import com.smartclinic.scheduling.dto.LeaveRequest;
import com.smartclinic.scheduling.dto.LeaveResponse;
import com.smartclinic.scheduling.dto.SlotResponse;
import com.smartclinic.scheduling.service.DoctorScheduleService;
import com.smartclinic.scheduling.service.DoctorService;
import com.smartclinic.scheduling.service.SlotService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/doctors")
public class DoctorController {

    private final DoctorService doctorService;
    private final DoctorScheduleService scheduleService;
    private final SlotService slotService;

    public DoctorController(DoctorService doctorService, DoctorScheduleService scheduleService,
                            SlotService slotService) {
        this.doctorService = doctorService;
        this.scheduleService = scheduleService;
        this.slotService = slotService;
    }

    @GetMapping
    public List<DoctorResponse> list() {
        return doctorService.list();
    }

    @PreAuthorize("hasRole('CLINIC_ADMIN')")
    @PutMapping("/{id}")
    public DoctorResponse updateProfile(@PathVariable UUID id, @Valid @RequestBody DoctorProfileRequest request) {
        return doctorService.updateProfile(id, request);
    }

    @GetMapping("/{id}/slots")
    public List<SlotResponse> listSlots(@PathVariable UUID id, @RequestParam LocalDate date) {
        return slotService.list(id, date);
    }

    @GetMapping("/{id}/availability")
    public List<DoctorAvailabilityResponse> listAvailability(@PathVariable UUID id) {
        return scheduleService.listAvailability(id);
    }

    @PreAuthorize("hasRole('CLINIC_ADMIN')")
    @PutMapping("/{id}/availability/{day}")
    public DoctorAvailabilityResponse saveAvailability(@PathVariable UUID id, @PathVariable DayOfWeek day,
                                                       @Valid @RequestBody AvailabilityRequest request) {
        return scheduleService.saveAvailability(id, day, request);
    }

    @PreAuthorize("hasRole('CLINIC_ADMIN')")
    @DeleteMapping("/{id}/availability/{day}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAvailability(@PathVariable UUID id, @PathVariable DayOfWeek day) {
        scheduleService.deleteAvailability(id, day);
    }

    @GetMapping("/{id}/leaves")
    public List<LeaveResponse> listLeaves(@PathVariable UUID id) {
        return scheduleService.listLeaves(id);
    }

    @PreAuthorize("hasRole('CLINIC_ADMIN')")
    @PostMapping("/{id}/leaves")
    @ResponseStatus(HttpStatus.CREATED)
    public LeaveResponse addLeave(@PathVariable UUID id, @Valid @RequestBody LeaveRequest request) {
        return scheduleService.addLeave(id, request);
    }

    @PreAuthorize("hasRole('CLINIC_ADMIN')")
    @DeleteMapping("/{id}/leaves/{leaveId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLeave(@PathVariable UUID id, @PathVariable UUID leaveId) {
        scheduleService.deleteLeave(id, leaveId);
    }
}
