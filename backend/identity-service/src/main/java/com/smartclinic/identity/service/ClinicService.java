package com.smartclinic.identity.service;

import com.smartclinic.identity.dto.ClinicResponse;
import com.smartclinic.identity.dto.CreateClinicRequest;
import com.smartclinic.identity.entity.Clinic;
import com.smartclinic.identity.repository.ClinicRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

@Service
public class ClinicService {

    private final ClinicRepository clinicRepository;
    private final StaffService staffService;

    public ClinicService(ClinicRepository clinicRepository,
                         StaffService staffService) {
        this.clinicRepository = clinicRepository;
        this.staffService = staffService;
    }

    @Transactional
    public ClinicResponse createClinic(CreateClinicRequest request) {

        // 1. Create Clinic
        Clinic clinic = new Clinic();
        clinic.setName(request.getClinicName());
        clinic.setEmail(request.getEmail());
        clinic.setPhone(request.getPhone());

        Clinic savedClinic = clinicRepository.save(clinic);

        // 2. Create Admin User
        staffService.createAdmin(
                savedClinic,
                request.getEmail(),
                request.getPassword()
        );

        return ClinicResponse.from(savedClinic);
    }
}
