package com.smartclinic.scheduling.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.Role;
import com.smartclinic.identity.event.StaffCreated;
import com.smartclinic.identity.event.StaffUpdated;
import com.smartclinic.scheduling.dto.DoctorProfileRequest;
import com.smartclinic.scheduling.dto.DoctorResponse;
import com.smartclinic.scheduling.entity.Doctor;
import com.smartclinic.scheduling.repository.DoctorRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
public class DoctorService {

    private final DoctorRepository repository;

    public DoctorService(DoctorRepository repository) {
        this.repository = repository;
    }

    @EventListener
    @Transactional
    public void on(StaffCreated event) {
        if (event.role() == Role.DOCTOR) {
            repository.save(new Doctor(event.userId(), event.name()));
        }
    }

    @EventListener
    @Transactional
    public void on(StaffUpdated event) {
        repository.findByUserId(event.userId())
                .ifPresent(doctor -> doctor.updateFromStaff(event.name(), event.active()));
    }

    @Transactional(readOnly = true)
    public List<DoctorResponse> list() {
        return repository.findAllByOrderByName().stream().map(DoctorResponse::from).toList();
    }

    @Transactional
    public DoctorResponse updateProfile(UUID id, DoctorProfileRequest request) {
        Doctor doctor = find(id);
        doctor.updateProfile(request.specialization().trim(), request.consultationFee());
        return DoctorResponse.from(doctor);
    }

    /** A doctor of another clinic is reported as missing, so its existence is not revealed. */
    Doctor find(UUID id) {
        return repository.findById(id).orElseThrow(DoctorService::notFound);
    }

    Doctor findAndLock(UUID id) {
        return repository.findAndLock(id).orElseThrow(DoctorService::notFound);
    }

    private static ApiException notFound() {
        return ApiException.notFound("Doctor not found");
    }
}
