package com.smartclinic.scheduling.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.scheduling.dto.SlotResponse;
import com.smartclinic.scheduling.entity.AppointmentSlot;
import com.smartclinic.scheduling.entity.ClinicSettings;
import com.smartclinic.scheduling.entity.Doctor;
import com.smartclinic.scheduling.entity.SlotStatus;
import com.smartclinic.scheduling.repository.AppointmentSlotRepository;
import com.smartclinic.scheduling.repository.DoctorAvailabilityRepository;
import com.smartclinic.scheduling.repository.DoctorLeaveRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Slots are created the first time someone looks at a day, up to 14 days ahead. */
@Service
public class SlotService {

    private final DoctorService doctorService;
    private final ClinicSettingsService settingsService;
    private final DoctorAvailabilityRepository availabilityRepository;
    private final DoctorLeaveRepository leaveRepository;
    private final AppointmentSlotRepository slotRepository;

    public SlotService(DoctorService doctorService, ClinicSettingsService settingsService,
                       DoctorAvailabilityRepository availabilityRepository, DoctorLeaveRepository leaveRepository,
                       AppointmentSlotRepository slotRepository) {
        this.doctorService = doctorService;
        this.settingsService = settingsService;
        this.availabilityRepository = availabilityRepository;
        this.leaveRepository = leaveRepository;
        this.slotRepository = slotRepository;
    }

    @Transactional
    public List<SlotResponse> list(UUID doctorId, LocalDate date) {
        // The lock keeps two requests from creating the same slots, and keeps hours and leave from changing meanwhile.
        Doctor doctor = doctorService.findAndLock(doctorId);
        if (date.isBefore(settingsService.today()) || date.isAfter(settingsService.lastBookingDate())) {
            throw ApiException.badRequest("DATE_NOT_BOOKABLE",
                    "Choose a date from today up to " + ClinicSettingsService.BOOKING_DAYS + " days ahead");
        }
        if (!doctor.isActive()) {
            return List.of();
        }
        return existingAndMissing(doctor, date).stream()
                .map(slot -> new SlotResponse(slot.getId(), slot.getStartTime(), slot.getEndTime(),
                        slot.getStatus() == SlotStatus.OPEN && !hasPassed(slot)))
                .toList();
    }

    /** Marks the slot as booked, or fails if it is gone, in the past or already taken. */
    AppointmentSlot take(UUID slotId) {
        AppointmentSlot slot = slotRepository.findWithDoctor(slotId).orElseThrow(SlotService::justTaken);
        if (!slot.getDoctor().isActive()) {
            throw ApiException.conflict("DOCTOR_INACTIVE", "This doctor no longer takes appointments");
        }
        if (hasPassed(slot)) {
            throw ApiException.conflict("SLOT_IN_PAST", "This time has already passed");
        }
        if (slotRepository.take(slotId, CurrentUser.get().clinicId()) == 0) {
            throw justTaken();
        }
        return slot;
    }

    /** Removes the slot. If the doctor still works at that time, it comes back as open on the next look. */
    void free(UUID slotId) {
        slotRepository.free(slotId, CurrentUser.get().clinicId());
    }

    private List<AppointmentSlot> existingAndMissing(Doctor doctor, LocalDate date) {
        List<SlotCalculator.TimeRange> missing = missing(plan(doctor, date), find(doctor, date));
        slotRepository.saveAllAndFlush(missing.stream()
                .map(range -> new AppointmentSlot(doctor, date, range.start(), range.end()))
                .toList());
        return find(doctor, date);
    }

    private List<SlotCalculator.TimeRange> plan(Doctor doctor, LocalDate date) {
        if (leaveRepository.overlaps(doctor.getId(), date, date)) {
            return List.of();
        }
        ClinicSettings settings = settingsService.current();
        return availabilityRepository.findByDoctorIdAndDayOfWeek(doctor.getId(), date.getDayOfWeek())
                .map(hours -> SlotCalculator.calculate(hours.getStartTime(), hours.getEndTime(),
                        hours.getBreakStart(), hours.getBreakEnd(),
                        settings.getSlotDurationMinutes(), settings.getBufferTimeMinutes()))
                .orElse(List.of());
    }

    /** A booked slot from older hours can overlap a planned one. The planned one is then left out. */
    private static List<SlotCalculator.TimeRange> missing(List<SlotCalculator.TimeRange> planned,
                                                          List<AppointmentSlot> existing) {
        return planned.stream()
                .filter(range -> existing.stream().noneMatch(slot ->
                        range.start().isBefore(slot.getEndTime()) && range.end().isAfter(slot.getStartTime())))
                .toList();
    }

    private List<AppointmentSlot> find(Doctor doctor, LocalDate date) {
        return slotRepository.findByDoctorIdAndSlotDateOrderByStartTime(doctor.getId(), date);
    }

    private boolean hasPassed(AppointmentSlot slot) {
        LocalDate today = settingsService.today();
        return slot.getSlotDate().isBefore(today)
                || slot.getSlotDate().equals(today) && !slot.getStartTime().isAfter(settingsService.now());
    }

    private static ApiException justTaken() {
        return ApiException.conflict("SLOT_TAKEN", "This slot was just taken. Please choose another.");
    }
}
