package com.smartclinic.scheduling.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.scheduling.client.PatientDetails;
import com.smartclinic.scheduling.client.PatientDirectory;
import com.smartclinic.scheduling.entity.PatientRef;
import com.smartclinic.scheduling.event.PatientSaved;
import com.smartclinic.scheduling.repository.PatientRefRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
public class PatientRefService {

    private final PatientRefRepository repository;
    private final PatientDirectory patientDirectory;
    private final JdbcClient jdbc;

    public PatientRefService(PatientRefRepository repository, PatientDirectory patientDirectory, JdbcClient jdbc) {
        this.repository = repository;
        this.patientDirectory = patientDirectory;
        this.jdbc = jdbc;
    }

    @Transactional
    public void save(PatientSaved event) {
        PatientRef patient = repository.findById(event.patientId()).orElseGet(() -> new PatientRef(event.patientId()));
        patient.update(event.name(), event.phone());
        repository.save(patient);
    }

    /**
     * A receptionist often books seconds after adding a patient, before the event has arrived. Then the patient
     * service is asked directly. Known patients can be booked even when that service is down.
     */
    public void ensureKnown(UUID id) {
        if (repository.existsById(id)) {
            return;
        }
        PatientDetails patient = patientDirectory.find(id);
        // The event can arrive at this very moment. Whoever is first wins, and both have the same data.
        jdbc.sql("""
                        INSERT INTO scheduling.patient_refs (id, clinic_id, name, phone)
                        VALUES (:id, :clinicId, :name, :phone) ON CONFLICT (id) DO NOTHING""")
                .param("id", patient.id())
                .param("clinicId", CurrentUser.get().clinicId())
                .param("name", patient.name())
                .param("phone", patient.phone())
                .update();
    }

    PatientRef find(UUID id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Patient not found"));
    }
}
