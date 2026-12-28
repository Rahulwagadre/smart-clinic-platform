package com.smartclinic.doctor.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.doctor.dto.CreateDoctorRequest;
import com.smartclinic.doctor.dto.DoctorResponse;
import com.smartclinic.doctor.entity.Doctor;
import com.smartclinic.doctor.repository.DoctorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;

    public DoctorService(DoctorRepository doctorRepository) {
        this.doctorRepository = doctorRepository;
    }

    @Transactional
    public DoctorResponse createDoctor(CreateDoctorRequest request) {
        Doctor doctor = new Doctor();
        doctor.setName(request.getName());
        doctor.setEmail(request.getEmail());
        doctor.setPhone(request.getPhone());
        doctor.setSpecialization(request.getSpecialization());
        return DoctorResponse.from(doctorRepository.save(doctor));
    }

    @Transactional(readOnly = true)
    public List<DoctorResponse> listDoctors() {
        return doctorRepository.findAllByOrderByName().stream().map(DoctorResponse::from).toList();
    }

    /** A doctor of another clinic is reported as missing, so its existence is not revealed. */
    @Transactional(readOnly = true)
    public Doctor getDoctor(UUID doctorId) {
        return doctorRepository.findById(doctorId)
                .orElseThrow(() -> ApiException.notFound("Doctor not found"));
    }
}
