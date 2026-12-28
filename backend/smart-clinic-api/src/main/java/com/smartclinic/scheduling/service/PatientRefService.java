package com.smartclinic.scheduling.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.patient.event.PatientSaved;
import com.smartclinic.scheduling.entity.PatientRef;
import com.smartclinic.scheduling.repository.PatientRefRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
public class PatientRefService {

    private final PatientRefRepository repository;

    public PatientRefService(PatientRefRepository repository) {
        this.repository = repository;
    }

    @EventListener
    @Transactional
    public void on(PatientSaved event) {
        PatientRef patient = repository.findById(event.patientId()).orElseGet(() -> new PatientRef(event.patientId()));
        patient.update(event.name(), event.phone());
        repository.save(patient);
    }

    PatientRef find(UUID id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Patient not found"));
    }
}
