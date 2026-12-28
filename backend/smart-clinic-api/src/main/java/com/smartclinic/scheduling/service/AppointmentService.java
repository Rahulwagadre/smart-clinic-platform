package com.smartclinic.scheduling.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.common.security.Role;
import com.smartclinic.patient.event.VisitCompleted;
import com.smartclinic.scheduling.dto.AppointmentResponse;
import com.smartclinic.scheduling.dto.BookingRequest;
import com.smartclinic.scheduling.entity.Appointment;
import com.smartclinic.scheduling.entity.AppointmentSlot;
import com.smartclinic.scheduling.entity.AppointmentStatus;
import com.smartclinic.scheduling.entity.Doctor;
import com.smartclinic.scheduling.entity.PatientRef;
import com.smartclinic.scheduling.event.AppointmentBooked;
import com.smartclinic.scheduling.event.AppointmentCancelled;
import com.smartclinic.scheduling.event.AppointmentCheckedIn;
import com.smartclinic.scheduling.event.AppointmentCompleted;
import com.smartclinic.scheduling.event.AppointmentMoved;
import com.smartclinic.scheduling.repository.AppointmentRepository;
import com.smartclinic.scheduling.repository.DoctorRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AppointmentService {

    private final AppointmentRepository repository;
    private final DoctorRepository doctorRepository;
    private final SlotService slotService;
    private final PatientRefService patientRefService;
    private final ClinicSettingsService settingsService;
    private final ApplicationEventPublisher events;

    public AppointmentService(AppointmentRepository repository, DoctorRepository doctorRepository,
                              SlotService slotService, PatientRefService patientRefService,
                              ClinicSettingsService settingsService, ApplicationEventPublisher events) {
        this.repository = repository;
        this.doctorRepository = doctorRepository;
        this.slotService = slotService;
        this.patientRefService = patientRefService;
        this.settingsService = settingsService;
        this.events = events;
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
        Appointment a = repository.saveAndFlush(new Appointment(slot, patient, request.reason()));
        events.publishEvent(new AppointmentBooked(a.getId(), a.getClinicId(), a.getDoctor().getUserId(),
                patient.getName(), a.getAppointmentDate(), a.getStartTime()));
        return AppointmentResponse.from(a);
    }

    @Transactional
    public AppointmentResponse reschedule(UUID id, UUID newSlotId) {
        Appointment appointment = find(id);
        UUID oldSlotId = appointment.getSlotId();
        UUID oldDoctorUserId = appointment.getDoctor().getUserId();
        appointment.moveTo(slotService.take(newSlotId));
        repository.saveAndFlush(appointment);
        slotService.free(oldSlotId);
        events.publishEvent(new AppointmentMoved(id, appointment.getClinicId(), oldDoctorUserId,
                appointment.getDoctor().getUserId(), appointment.getPatient().getName(),
                appointment.getAppointmentDate(), appointment.getStartTime()));
        return AppointmentResponse.from(appointment);
    }

    @Transactional
    public AppointmentResponse cancel(UUID id) {
        Appointment appointment = find(id);
        UUID slotId = appointment.getSlotId();
        appointment.cancel();
        repository.saveAndFlush(appointment);
        slotService.free(slotId);
        events.publishEvent(new AppointmentCancelled(id, appointment.getClinicId(),
                appointment.getDoctor().getUserId(), appointment.getPatient().getName(),
                appointment.getAppointmentDate(), appointment.getStartTime()));
        return AppointmentResponse.from(appointment);
    }

    @Transactional
    public AppointmentResponse checkIn(UUID id) {
        Appointment appointment = find(id);
        appointment.checkIn(settingsService.today());
        repository.saveAndFlush(appointment);
        events.publishEvent(new AppointmentCheckedIn(id, appointment.getClinicId(),
                appointment.getDoctor().getUserId(), appointment.getDoctor().getName(),
                appointment.getPatient().getId(), appointment.getPatient().getName(),
                appointment.getAppointmentDate(), appointment.getStartTime(), appointment.getReason()));
        return AppointmentResponse.from(appointment);
    }

    @Transactional
    public AppointmentResponse markNoShow(UUID id) {
        Appointment appointment = find(id);
        appointment.markNoShow(settingsService.today());
        return AppointmentResponse.from(appointment);
    }

    @EventListener
    @Transactional
    public void on(VisitCompleted event) {
        Appointment appointment = find(event.appointmentId());
        appointment.complete();
        events.publishEvent(new AppointmentCompleted(appointment.getId(), appointment.getClinicId(),
                appointment.getPatient().getId(), appointment.getPatient().getName(),
                appointment.getPatient().getPhone(), appointment.getDoctor().getName(),
                appointment.getAppointmentDate(), appointment.getConsultationFee()));
    }

    /** Every status is present, with 0 when there is none. */
    @Transactional(readOnly = true)
    public Map<AppointmentStatus, Long> countByStatus(LocalDate date) {
        Map<AppointmentStatus, Long> counts = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus status : AppointmentStatus.values()) {
            counts.put(status, 0L);
        }
        repository.countByStatus(date).forEach(count -> counts.put(count.getStatus(), count.getTotal()));
        return counts;
    }

    private Appointment find(UUID id) {
        return repository.findDetailed(id).orElseThrow(() -> ApiException.notFound("Appointment not found"));
    }
}
