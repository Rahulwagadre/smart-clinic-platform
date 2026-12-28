package com.smartclinic.scheduling.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.UUID;

/** Calls the patient service directly. Used only when the user is waiting and the local copy has no answer. */
@FeignClient(name = "patient-service", url = "${app.services.patient}", configuration = ForwardLogin.class)
interface PatientClient {

    @GetMapping("/api/v1/patients/{id}")
    PatientDetails get(@PathVariable UUID id);
}
