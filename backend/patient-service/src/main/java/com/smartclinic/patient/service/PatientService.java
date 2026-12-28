package com.smartclinic.patient.service;

import com.smartclinic.common.MonthRange;
import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.PageResponse;
import com.smartclinic.common.messaging.Outbox;
import com.smartclinic.patient.dto.PatientRequest;
import com.smartclinic.patient.dto.PatientResponse;
import com.smartclinic.patient.dto.PatientSummary;
import com.smartclinic.patient.entity.Patient;
import com.smartclinic.patient.event.PatientSaved;
import com.smartclinic.patient.repository.PatientRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;

@Service
public class PatientService {

    private final PatientRepository repository;
    private final Outbox outbox;

    public PatientService(PatientRepository repository, Outbox outbox) {
        this.repository = repository;
        this.outbox = outbox;
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientResponse> search(String query, int page, int size) {
        String escaped = query.trim().toLowerCase(Locale.ROOT).replaceAll("([\\\\%_])", "\\\\$1");
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by("name", "id"));
        return PageResponse.from(repository.search("%" + escaped + "%", pageRequest), PatientResponse::from);
    }

    @Transactional(readOnly = true)
    public PatientResponse get(UUID id) {
        return PatientResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public PatientSummary summary(YearMonth month, ZoneId zone) {
        MonthRange range = MonthRange.of(month, zone);
        return new PatientSummary(repository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(range.start(), range.end()));
    }

    @Transactional
    public PatientResponse create(PatientRequest request) {
        return save(new Patient(), request);
    }

    @Transactional
    public PatientResponse update(UUID id, PatientRequest request) {
        return save(find(id), request);
    }

    private PatientResponse save(Patient patient, PatientRequest request) {
        patient.update(request.name().trim(), request.phone().trim(), request.dateOfBirth(), request.gender(),
                request.allergies());
        Patient saved = repository.saveAndFlush(patient);
        outbox.save(Topics.PATIENTS, saved.getId(), saved.getClinicId(),
                new PatientSaved(saved.getId(), saved.getClinicId(), saved.getName(), saved.getPhone()));
        return PatientResponse.from(saved);
    }

    private Patient find(UUID id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Patient not found"));
    }
}
