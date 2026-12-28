package com.smartclinic.scheduling.client;

import com.smartclinic.common.exception.ApiException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.stereotype.Component;
import java.util.UUID;

/**
 * Asks the patient service, with limits: at most 2 seconds, one more try, and after repeated failures no calls at all
 * for a while, so that a slow service does not slow this one down. The numbers are in application.yml.
 */
@Component
public class PatientDirectory {

    private static final String NAME = "patient-service";

    private final PatientClient client;

    PatientDirectory(PatientClient client) {
        this.client = client;
    }

    @Retry(name = NAME, fallbackMethod = "explain")
    @CircuitBreaker(name = NAME)
    public PatientDetails find(UUID id) {
        return client.get(id);
    }

    @SuppressWarnings("unused") // Called by Resilience4j when the last try has failed.
    private PatientDetails explain(UUID id, Exception error) {
        if (error instanceof FeignException.NotFound) {
            throw ApiException.notFound("Patient not found");
        }
        throw ApiException.unavailable("PATIENT_NOT_CHECKED",
                "This new patient can't be booked right now. Please try again shortly.");
    }
}
