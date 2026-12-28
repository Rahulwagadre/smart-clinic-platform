package com.smartclinic.scheduling;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Booking someone whose event has not arrived yet asks the patient service directly. */
class PatientLookupTest extends ApiTest {

    @Autowired
    CircuitBreakerRegistry circuitBreakers;

    private CircuitBreaker circuitBreaker;
    private TestClinic clinic;
    private String doctorId;

    @BeforeEach
    void prepare() throws Exception {
        circuitBreaker = circuitBreakers.circuitBreaker("patient-service");
        circuitBreaker.reset();
        clinic = newClinic();
        doctorId = newDoctor(clinic);
    }

    @Test
    void aBrandNewPatientIsLookedUpOnceWithTheUsersOwnLogin() throws Exception {
        String patientId = PATIENT_SERVICE.add("Vikram Shah");

        bookAt("09:00", patientId).andExpect(status().isCreated()).andExpect(jsonPath("$.patientName").value("Vikram Shah"));
        bookAt("09:30", patientId).andExpect(status().isCreated());

        assertThat(PATIENT_SERVICE.calls).hasValue(1);
        assertThat(PATIENT_SERVICE.lastToken).isEqualTo("Bearer " + clinic.token());
    }

    @Test
    void anUnknownPatientIsNotAFailureOfTheService() throws Exception {
        for (int i = 0; i < 10; i++) {
            bookAt("09:00", UUID.randomUUID().toString()).andExpect(status().isNotFound());
        }
        assertThat(PATIENT_SERVICE.calls).as("one call each, no second try").hasValue(10);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void whenTheServiceIsDownKnownPatientsCanStillBeBooked() throws Exception {
        String known = newPatient(clinic, "Asha");
        String unknown = PATIENT_SERVICE.add("Vikram Shah");
        PATIENT_SERVICE.status = 500;

        bookAt("09:00", unknown).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("PATIENT_NOT_CHECKED"));
        assertThat(PATIENT_SERVICE.calls).as("one more try").hasValue(2);
        bookAt("09:00", known).andExpect(status().isCreated());
    }

    @Test
    void aSlowServiceIsLeftAloneAfterRepeatedFailures() throws Exception {
        String patientId = PATIENT_SERVICE.add("Vikram Shah");
        PATIENT_SERVICE.delayMillis = 5_000;
        for (int i = 0; i < 3; i++) {
            bookAt("09:00", patientId).andExpect(status().isServiceUnavailable());
        }
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        int calls = PATIENT_SERVICE.calls.get();

        Instant start = Instant.now();
        bookAt("09:00", patientId).andExpect(status().isServiceUnavailable());

        assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(1));
        assertThat(PATIENT_SERVICE.calls).hasValue(calls);
    }

    private ResultActions bookAt(String time, String patientId) throws Exception {
        return book(clinic, slotAt(clinic, doctorId, MONDAY, time), patientId);
    }
}
