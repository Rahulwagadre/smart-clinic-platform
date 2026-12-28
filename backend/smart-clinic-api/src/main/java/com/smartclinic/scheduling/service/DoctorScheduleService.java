package com.smartclinic.scheduling.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.scheduling.dto.AvailabilityRequest;
import com.smartclinic.scheduling.dto.DoctorAvailabilityResponse;
import com.smartclinic.scheduling.dto.LeaveRequest;
import com.smartclinic.scheduling.dto.LeaveResponse;
import com.smartclinic.scheduling.entity.AppointmentStatus;
import com.smartclinic.scheduling.entity.Doctor;
import com.smartclinic.scheduling.entity.DoctorAvailability;
import com.smartclinic.scheduling.entity.DoctorLeave;
import com.smartclinic.scheduling.repository.AppointmentRepository;
import com.smartclinic.scheduling.repository.AppointmentSlotRepository;
import com.smartclinic.scheduling.repository.DoctorAvailabilityRepository;
import com.smartclinic.scheduling.repository.DoctorLeaveRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Weekly hours and leave. A change removes the doctor's open slots, and {@link SlotService} creates them
 * again when someone next looks. Booked appointments are never touched.
 */
@Service
public class DoctorScheduleService {

    private static final LocalDate FAR_FUTURE = LocalDate.of(9999, 12, 31);

    private final DoctorService doctorService;
    private final ClinicSettingsService settingsService;
    private final DoctorAvailabilityRepository availabilityRepository;
    private final DoctorLeaveRepository leaveRepository;
    private final AppointmentSlotRepository slotRepository;
    private final AppointmentRepository appointmentRepository;

    public DoctorScheduleService(DoctorService doctorService, ClinicSettingsService settingsService,
                                 DoctorAvailabilityRepository availabilityRepository,
                                 DoctorLeaveRepository leaveRepository, AppointmentSlotRepository slotRepository,
                                 AppointmentRepository appointmentRepository) {
        this.doctorService = doctorService;
        this.settingsService = settingsService;
        this.availabilityRepository = availabilityRepository;
        this.leaveRepository = leaveRepository;
        this.slotRepository = slotRepository;
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional(readOnly = true)
    public List<DoctorAvailabilityResponse> listAvailability(UUID doctorId) {
        doctorService.find(doctorId);
        return availabilityRepository.findByDoctorId(doctorId).stream()
                .sorted(Comparator.comparing(DoctorAvailability::getDayOfWeek))
                .map(DoctorAvailabilityResponse::from)
                .toList();
    }

    @Transactional
    public DoctorAvailabilityResponse saveAvailability(UUID doctorId, DayOfWeek day, AvailabilityRequest request) {
        checkHours(request);
        Doctor doctor = doctorService.findAndLock(doctorId);
        DoctorAvailability availability = availabilityRepository.findByDoctorIdAndDayOfWeek(doctorId, day)
                .orElseGet(DoctorAvailability::new);
        availability.setDoctor(doctor);
        availability.setDayOfWeek(day);
        availability.setStartTime(request.startTime());
        availability.setEndTime(request.endTime());
        availability.setBreakStart(request.breakStart());
        availability.setBreakEnd(request.breakEnd());
        availabilityRepository.save(availability);
        removeOpenSlots(doctorId, settingsService.today(), FAR_FUTURE);
        return DoctorAvailabilityResponse.from(availability);
    }

    @Transactional
    public void deleteAvailability(UUID doctorId, DayOfWeek day) {
        doctorService.findAndLock(doctorId);
        availabilityRepository.findByDoctorIdAndDayOfWeek(doctorId, day).ifPresent(availabilityRepository::delete);
        removeOpenSlots(doctorId, settingsService.today(), FAR_FUTURE);
    }

    @Transactional(readOnly = true)
    public List<LeaveResponse> listLeaves(UUID doctorId) {
        doctorService.find(doctorId);
        return leaveRepository.findByDoctorIdAndToDateGreaterThanEqualOrderByFromDate(doctorId, settingsService.today())
                .stream().map(LeaveResponse::from).toList();
    }

    @Transactional
    public LeaveResponse addLeave(UUID doctorId, LeaveRequest request) {
        LocalDate from = request.fromDate();
        LocalDate to = request.toDate();
        if (from.isAfter(to) || from.isBefore(settingsService.today())) {
            throw ApiException.badRequest("INVALID_DATES", "Choose dates from today onwards, in order");
        }
        Doctor doctor = doctorService.findAndLock(doctorId);
        if (leaveRepository.overlaps(doctorId, from, to)) {
            throw ApiException.conflict("LEAVE_EXISTS", "The doctor already has leave in these dates");
        }

        // Removing open slots first makes a booking that is in progress finish, so the count below includes it.
        removeOpenSlots(doctorId, from, to);
        long booked = appointmentRepository.countByDoctorIdAndAppointmentDateBetweenAndStatusIn(
                doctorId, from, to, List.of(AppointmentStatus.BOOKED, AppointmentStatus.CHECKED_IN));
        if (booked > 0) {
            throw ApiException.conflict("LEAVE_HAS_APPOINTMENTS",
                    "Move or cancel the " + booked + " booked appointment(s) in these dates first");
        }
        return LeaveResponse.from(leaveRepository.save(new DoctorLeave(doctor, from, to)));
    }

    @Transactional
    public void deleteLeave(UUID doctorId, UUID leaveId) {
        leaveRepository.delete(leaveRepository.findByIdAndDoctorId(leaveId, doctorId)
                .orElseThrow(() -> ApiException.notFound("Leave not found")));
    }

    private void removeOpenSlots(UUID doctorId, LocalDate from, LocalDate to) {
        slotRepository.deleteOpen(doctorId, CurrentUser.get().clinicId(), from, to);
    }

    private static void checkHours(AvailabilityRequest request) {
        LocalTime start = request.startTime();
        LocalTime end = request.endTime();
        LocalTime breakStart = request.breakStart();
        LocalTime breakEnd = request.breakEnd();

        if (!start.isBefore(end)) {
            throw ApiException.badRequest("INVALID_HOURS", "End time must be after start time");
        }
        if ((breakStart == null) != (breakEnd == null)) {
            throw ApiException.badRequest("INVALID_BREAK", "Give both the start and the end of the break");
        }
        if (breakStart != null
                && (!breakStart.isBefore(breakEnd) || breakStart.isBefore(start) || breakEnd.isAfter(end))) {
            throw ApiException.badRequest("INVALID_BREAK", "The break must be inside the working hours");
        }
    }
}
