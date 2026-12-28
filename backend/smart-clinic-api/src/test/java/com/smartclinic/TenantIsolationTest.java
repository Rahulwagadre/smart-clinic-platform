package com.smartclinic;

import com.smartclinic.doctor.repository.DoctorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Clinic A tries to reach clinic B's data through every endpoint. */
class TenantIsolationTest extends ApiTest {

    @Autowired
    DoctorRepository doctorRepository;

    private TestClinic clinicA;
    private TestClinic clinicB;
    private String doctorOfB;

    @BeforeEach
    void createTwoClinics() throws Exception {
        clinicA = newClinic();
        clinicB = newClinic();
        doctorOfB = newDoctor(clinicB);
        saveSettings(clinicB, 30);
        saveMondayHours(clinicB, doctorOfB);
        post("/doctors/" + doctorOfB + "/slots?date=" + MONDAY, clinicB.token(), null).andExpect(status().isOk());
    }

    @Test
    void doctorListShowsOnlyOwnDoctors() throws Exception {
        String doctorOfA = newDoctor(clinicA);

        get("/doctors", clinicA.token())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(doctorOfA));
    }

    @Test
    void anotherClinicsDoctorLooksMissing() throws Exception {
        saveSettings(clinicA, 30);
        String doctor = "/doctors/" + doctorOfB;

        get(doctor + "/availability", clinicA.token()).andExpect(status().isNotFound());
        put(doctor + "/availability", clinicA.token(), MONDAY_HOURS).andExpect(status().isNotFound());
        get(doctor + "/slots?date=" + MONDAY, clinicA.token()).andExpect(status().isNotFound());
        post(doctor + "/slots?date=" + MONDAY, clinicA.token(), null).andExpect(status().isNotFound());
    }

    @Test
    void settingsBelongToTheClinicInTheToken() throws Exception {
        get("/clinic-settings", clinicA.token()).andExpect(status().isNotFound());

        saveSettings(clinicA, 15);

        get("/clinic-settings", clinicA.token()).andExpect(jsonPath("$.slotDurationMinutes").value(15));
        get("/clinic-settings", clinicB.token()).andExpect(jsonPath("$.slotDurationMinutes").value(30));
    }

    @Test
    void clinicIdInTheRequestBodyIsIgnored() throws Exception {
        String clinicIdOfB = read(get("/me", clinicB.token()), "$.clinicId");

        post("/doctors", clinicA.token(), """
                {"clinicId": "%s", "name": "Dr Intruder", "email": "x@example.com", "phone": "9", "specialization": "None"}
                """.formatted(clinicIdOfB)).andExpect(status().isCreated());

        get("/doctors", clinicB.token()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void codeRunningWithoutALoginSeesNoTenantData() {
        assertThat(doctorRepository.findAll()).isEmpty();
        assertThat(doctorRepository.findById(UUID.fromString(doctorOfB))).isEmpty();
    }
}
