package com.smartclinic.doctor.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.doctor.dto.CreateDoctorAvailabilityRequest;
import com.smartclinic.doctor.dto.DoctorAvailabilityResponse;
import com.smartclinic.doctor.entity.Doctor;
import com.smartclinic.doctor.entity.DoctorAvailability;
import com.smartclinic.doctor.repository.DoctorAvailabilityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class DoctorAvailabilityService {

    private final DoctorService doctorService;
    private final DoctorAvailabilityRepository availabilityRepository;

    public DoctorAvailabilityService(DoctorService doctorService,
                                     DoctorAvailabilityRepository availabilityRepository) {
        this.doctorService = doctorService;
        this.availabilityRepository = availabilityRepository;
    }

    /** Sets the hours for one weekday, replacing any earlier hours for that day. */
    @Transactional
    public DoctorAvailabilityResponse saveAvailability(UUID doctorId, CreateDoctorAvailabilityRequest request) {
        checkHours(request);
        Doctor doctor = doctorService.getDoctor(doctorId);

        DoctorAvailability availability = availabilityRepository
                .findByDoctorIdAndDayOfWeek(doctorId, request.getDayOfWeek())
                .orElseGet(DoctorAvailability::new);
        availability.setDoctor(doctor);
        availability.setDayOfWeek(request.getDayOfWeek());
        availability.setStartTime(request.getStartTime());
        availability.setEndTime(request.getEndTime());
        availability.setBreakStart(request.getBreakStart());
        availability.setBreakEnd(request.getBreakEnd());
        return DoctorAvailabilityResponse.from(availabilityRepository.save(availability));
    }

    @Transactional(readOnly = true)
    public List<DoctorAvailabilityResponse> listAvailability(UUID doctorId) {
        doctorService.getDoctor(doctorId);
        return availabilityRepository.findByDoctorId(doctorId).stream()
                .sorted(Comparator.comparing(DoctorAvailability::getDayOfWeek))
                .map(DoctorAvailabilityResponse::from)
                .toList();
    }

    private void checkHours(CreateDoctorAvailabilityRequest request) {
        LocalTime start = request.getStartTime();
        LocalTime end = request.getEndTime();
        LocalTime breakStart = request.getBreakStart();
        LocalTime breakEnd = request.getBreakEnd();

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
