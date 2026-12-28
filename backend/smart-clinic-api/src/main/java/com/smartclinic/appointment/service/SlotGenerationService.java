package com.smartclinic.appointment.service;

import com.smartclinic.appointment.dto.SlotResponse;
import com.smartclinic.appointment.entity.AppointmentSlot;
import com.smartclinic.appointment.repository.AppointmentSlotRepository;
import com.smartclinic.clinic.entity.ClinicConfiguration;
import com.smartclinic.clinic.service.ClinicConfigurationService;
import com.smartclinic.common.exception.ApiException;
import com.smartclinic.doctor.entity.Doctor;
import com.smartclinic.doctor.entity.DoctorAvailability;
import com.smartclinic.doctor.repository.DoctorAvailabilityRepository;
import com.smartclinic.doctor.service.DoctorService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class SlotGenerationService {

    private final DoctorService doctorService;
    private final DoctorAvailabilityRepository availabilityRepository;
    private final ClinicConfigurationService configurationService;
    private final AppointmentSlotRepository slotRepository;

    public SlotGenerationService(DoctorService doctorService,
                                 DoctorAvailabilityRepository availabilityRepository,
                                 ClinicConfigurationService configurationService,
                                 AppointmentSlotRepository slotRepository) {
        this.doctorService = doctorService;
        this.availabilityRepository = availabilityRepository;
        this.configurationService = configurationService;
        this.slotRepository = slotRepository;
    }

    /** Creates the slots for one day. If they already exist, they are returned unchanged. */
    @Transactional
    public List<SlotResponse> generateSlots(UUID doctorId, LocalDate date) {
        Doctor doctor = doctorService.getDoctor(doctorId);

        List<AppointmentSlot> slots = slotRepository.findByDoctorIdAndSlotDateOrderByStartTime(doctorId, date);
        if (slots.isEmpty()) {
            slots = slotRepository.saveAll(buildSlots(doctor, date));
        }
        return slots.stream().map(SlotResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> listSlots(UUID doctorId, LocalDate date) {
        doctorService.getDoctor(doctorId);
        return slotRepository.findByDoctorIdAndSlotDateOrderByStartTime(doctorId, date).stream()
                .map(SlotResponse::from)
                .toList();
    }

    private List<AppointmentSlot> buildSlots(Doctor doctor, LocalDate date) {
        ClinicConfiguration config = configurationService.getConfiguration();
        DoctorAvailability availability = availabilityRepository
                .findByDoctorIdAndDayOfWeek(doctor.getId(), date.getDayOfWeek())
                .orElseThrow(() -> ApiException.badRequest("DOCTOR_NOT_AVAILABLE",
                        "The doctor does not work on this day"));

        return SlotCalculator.calculate(
                        availability.getStartTime(), availability.getEndTime(),
                        availability.getBreakStart(), availability.getBreakEnd(),
                        config.getSlotDurationMinutes(), config.getBufferTimeMinutes())
                .stream()
                .map(range -> newSlot(doctor, date, range))
                .toList();
    }

    private AppointmentSlot newSlot(Doctor doctor, LocalDate date, SlotCalculator.TimeRange range) {
        AppointmentSlot slot = new AppointmentSlot();
        slot.setDoctor(doctor);
        slot.setSlotDate(date);
        slot.setStartTime(range.start());
        slot.setEndTime(range.end());
        return slot;
    }
}
