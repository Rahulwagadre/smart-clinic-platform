package com.smartclinic.patient.controller;

import com.smartclinic.patient.dto.QueueItemResponse;
import com.smartclinic.patient.dto.VisitRequest;
import com.smartclinic.patient.dto.VisitResponse;
import com.smartclinic.patient.service.VisitService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.UUID;

/** Medical notes are for doctors only. */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('DOCTOR')")
public class VisitController {

    private final VisitService service;

    public VisitController(VisitService service) {
        this.service = service;
    }

    @GetMapping("/visits/queue")
    public List<QueueItemResponse> queue() {
        return service.queue();
    }

    @GetMapping("/visits/{id}")
    public VisitResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PutMapping("/visits/{id}")
    public VisitResponse save(@PathVariable UUID id, @Valid @RequestBody VisitRequest request) {
        return service.save(id, request);
    }

    @PostMapping("/visits/{id}/complete")
    public VisitResponse complete(@PathVariable UUID id) {
        return service.complete(id);
    }

    @GetMapping("/patients/{patientId}/visits")
    public List<VisitResponse> history(@PathVariable UUID patientId) {
        return service.history(patientId);
    }
}
