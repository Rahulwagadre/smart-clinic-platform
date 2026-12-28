package com.smartclinic.scheduling.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.common.security.Role;
import com.smartclinic.scheduling.dto.AppointmentResponse;
import com.smartclinic.scheduling.dto.BookingRequest;
import com.smartclinic.scheduling.entity.Appointment;
import com.smartclinic.scheduling.entity.AppointmentSlot;
import com.smartclinic.scheduling.entity.Doctor;
import com.smartclinic.scheduling.entity.PatientRef;
import com.smartclinic.scheduling.repository.AppointmentRepository;
import com.smartclinic.scheduling.repository.DoctorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class AppointmentService {

    private final AppointmentRepository repository;
    private final DoctorRepository doctorRepository;
    private final SlotService slotService;
    private final PatientRefService patientRefService;
    private final ClinicSettingsService settingsService;

    public AppointmentService(AppointmentRepository repository, DoctorRepository doctorRepository,
                              SlotService slotService, PatientRefService patientRefService,
                              ClinicSettingsService settingsService) {
        this.repository = repository;
        this.doctorRepository = doctorRepository;
        this.slotService = slotService;
        this.patientRefService = patientRefService;
        this.settingsService = settingsService;
    }

    /** Doctors only see their own day, whatever they ask for. */
    @Transactional(readOnly = true)
    public List<AppointmentResponse> listDay(LocalDate date, UUID doctorId) {
        CurrentUser user = CurrentUser.get();
        if (user.role() == Role.DOCTOR) {
            doctorId = doctorRepository.findByUserId(user.userId()).map(Doctor::getId)
                    .orElseThrow(() -> ApiException.notFound("Doctor not found"));
        }
        return repository.findDay(date, doctorId).stream().map(AppointmentResponse::from).toList();
    }

    @Transactional
    public AppointmentResponse book(BookingRequest request) {
        PatientRef patient = patientRefService.find(request.patientId());
        AppointmentSlot slot = slotService.take(request.slotId());
        return AppointmentResponse.from(repository.save(new Appointment(slot, patient, request.reason())));
    }

    @Transactional
    public AppointmentResponse reschedule(UUID id, UUID newSlotId) {
        Appointment appointment = find(id);
        UUID oldSlotId = appointment.getSlotId();
        appointment.moveTo(slotService.take(newSlotId));
        repository.saveAndFlush(appointment);
        slotService.free(oldSlotId);
        return AppointmentResponse.from(appointment);
    }

    @Transactional
    public AppointmentResponse cancel(UUID id) {
        Appointment appointment = find(id);
        UUID slotId = appointment.getSlotId();
        appointment.cancel();
        repository.saveAndFlush(appointment);
        slotService.free(slotId);
        return AppointmentResponse.from(appointment);
    }

    @Transactional
    public AppointmentResponse checkIn(UUID id) {
        Appointment appointment = find(id);
        appointment.checkIn(settingsService.today());
        return AppointmentResponse.from(appointment);
    }

    @Transactional
    public AppointmentResponse markNoShow(UUID id) {
        Appointment appointment = find(id);
        appointment.markNoShow(settingsService.today());
        return AppointmentResponse.from(appointment);
    }

    private Appointment find(UUID id) {
        return repository.findDetailed(id).orElseThrow(() -> ApiException.notFound("Appointment not found"));
    }
}
