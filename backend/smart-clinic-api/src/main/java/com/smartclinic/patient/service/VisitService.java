package com.smartclinic.patient.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.patient.dto.PrescriptionItemDto;
import com.smartclinic.patient.dto.QueueItemResponse;
import com.smartclinic.patient.dto.VisitRequest;
import com.smartclinic.patient.dto.VisitResponse;
import com.smartclinic.patient.entity.Patient;
import com.smartclinic.patient.entity.Visit;
import com.smartclinic.patient.entity.VisitStatus;
import com.smartclinic.patient.event.VisitCompleted;
import com.smartclinic.patient.repository.PatientRepository;
import com.smartclinic.patient.repository.VisitRepository;
import com.smartclinic.scheduling.event.AppointmentCheckedIn;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
public class VisitService {

    private final VisitRepository repository;
    private final PatientRepository patientRepository;
    private final ApplicationEventPublisher events;

    public VisitService(VisitRepository repository, PatientRepository patientRepository,
                        ApplicationEventPublisher events) {
        this.repository = repository;
        this.patientRepository = patientRepository;
        this.events = events;
    }

    @EventListener
    @Transactional
    public void on(AppointmentCheckedIn event) {
        Patient patient = patientRepository.findById(event.patientId())
                .orElseThrow(() -> ApiException.notFound("Patient not found"));
        repository.save(new Visit(event.appointmentId(), patient, event.doctorUserId(), event.doctorName(),
                event.date(), event.startTime(), event.reason()));
    }

    /** Patients who are waiting for the signed-in doctor. A visit left open yesterday stays in the list. */
    @Transactional(readOnly = true)
    public List<QueueItemResponse> queue() {
        return repository.findQueue(CurrentUser.get().userId()).stream().map(QueueItemResponse::from).toList();
    }

    /** Doctors of the clinic can read each other's completed visits, but not unfinished ones. */
    @Transactional(readOnly = true)
    public VisitResponse get(UUID id) {
        Visit visit = repository.findDetailed(id).orElseThrow(VisitService::notFound);
        if (visit.getStatus() == VisitStatus.OPEN && !isOwn(visit)) {
            throw notFound();
        }
        return VisitResponse.from(visit);
    }

    @Transactional(readOnly = true)
    public List<VisitResponse> history(UUID patientId) {
        if (!patientRepository.existsById(patientId)) {
            throw ApiException.notFound("Patient not found");
        }
        return repository.findHistory(patientId).stream().map(VisitResponse::from).toList();
    }

    @Transactional
    public VisitResponse save(UUID id, VisitRequest request) {
        Visit visit = findOwn(id);
        visit.write(request.temperatureF(), request.bloodPressure(), request.pulse(), request.weightKg(),
                request.notes(), request.diagnosis());
        for (PrescriptionItemDto item : request.prescription()) {
            visit.prescribe(item.medicine().trim(), item.dose(), item.frequency(), item.days(), item.instructions());
        }
        return VisitResponse.from(visit);
    }

    @Transactional
    public VisitResponse complete(UUID id) {
        Visit visit = findOwn(id);
        visit.complete();
        repository.saveAndFlush(visit);
        events.publishEvent(new VisitCompleted(id, visit.getClinicId(), visit.getAppointmentId()));
        return VisitResponse.from(visit);
    }

    private Visit findOwn(UUID id) {
        return repository.findDetailed(id).filter(VisitService::isOwn).orElseThrow(VisitService::notFound);
    }

    private static boolean isOwn(Visit visit) {
        return CurrentUser.get().userId().equals(visit.getDoctorUserId());
    }

    private static ApiException notFound() {
        return ApiException.notFound("Visit not found");
    }
}
