package com.smartclinic.scheduling.service;

import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.scheduling.dto.ClinicSettingsRequest;
import com.smartclinic.scheduling.dto.ClinicSettingsResponse;
import com.smartclinic.scheduling.entity.ClinicSettings;
import com.smartclinic.scheduling.repository.AppointmentSlotRepository;
import com.smartclinic.scheduling.repository.ClinicSettingsRepository;
import com.smartclinic.scheduling.repository.DoctorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;

@Service
public class ClinicSettingsService {

    /** Slots can be booked from today up to this many days ahead. */
    static final int BOOKING_DAYS = 14;

    private final ClinicSettingsRepository repository;
    private final AppointmentSlotRepository slotRepository;
    private final DoctorRepository doctorRepository;
    private final Clock clock;

    public ClinicSettingsService(ClinicSettingsRepository repository, AppointmentSlotRepository slotRepository,
                                 DoctorRepository doctorRepository, Clock clock) {
        this.repository = repository;
        this.slotRepository = slotRepository;
        this.doctorRepository = doctorRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ClinicSettingsResponse get() {
        return toResponse(current());
    }

    @Transactional
    public ClinicSettingsResponse save(ClinicSettingsRequest request) {
        // Nobody can create slots with the old length while this runs.
        doctorRepository.findAndLockAll();
        ClinicSettings settings = current();
        settings.update(request.slotDurationMinutes(), request.bufferTimeMinutes());
        repository.save(settings);
        // Open slots are created again with the new length when someone next looks at them.
        slotRepository.deleteOpenOfClinic(CurrentUser.get().clinicId(), today());
        return toResponse(settings);
    }

    /** A clinic that has not saved anything yet gets the defaults. */
    ClinicSettings current() {
        return repository.findByClinicId(CurrentUser.get().clinicId()).orElseGet(ClinicSettings::new);
    }

    LocalDate today() {
        return LocalDate.now(clock.withZone(current().getZone()));
    }

    LocalTime now() {
        return LocalTime.now(clock.withZone(current().getZone()));
    }

    LocalDate lastBookingDate() {
        return today().plusDays(BOOKING_DAYS);
    }

    private ClinicSettingsResponse toResponse(ClinicSettings settings) {
        return ClinicSettingsResponse.from(settings, today(), lastBookingDate());
    }
}
