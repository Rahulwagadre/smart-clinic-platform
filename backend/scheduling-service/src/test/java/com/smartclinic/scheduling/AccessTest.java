package com.smartclinic.scheduling;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AccessTest extends ApiTest {

    @Test
    void requestsNeedAValidToken() throws Exception {
        get("/doctors", null).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        get("/doctors", "made.up.token").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void onlyAdminsChangeTheSetup() throws Exception {
        TestClinic clinic = newClinic();
        String doctorId = newDoctor(clinic);

        for (String role : new String[]{"RECEPTIONIST", "DOCTOR"}) {
            String token = newStaff(clinic, role).token();
            put("/doctors/" + doctorId + "/availability/MONDAY", token, HOURS)
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
            call(HttpMethod.DELETE, "/doctors/" + doctorId + "/availability/MONDAY", token, null).andExpect(status().isForbidden());
            put("/clinic-settings", token, "{\"slotDurationMinutes\": 15, \"bufferTimeMinutes\": 0}").andExpect(status().isForbidden());
            get("/doctors", token).andExpect(status().isOk());
        }
    }

    @Test
    void staffChangesReachTheDoctorList() throws Exception {
        TestClinic clinic = newClinic();
        newStaff(clinic, "RECEPTIONIST");
        TestStaff doctor = newStaff(clinic, "DOCTOR");
        get("/doctors", clinic.token()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].name").value("Test DOCTOR"));

        receive(clinic, "StaffUpdated", """
                {"userId": "%s", "name": "Dr Rao", "active": false}
                """.formatted(doctor.id()));

        get("/doctors", clinic.token())
                .andExpect(jsonPath("$[0].name").value("Dr Rao")).andExpect(jsonPath("$[0].active").value(false));
    }

    @Test
    void unknownUrlAndBadIdAreClientErrors() throws Exception {
        String token = newClinic().token();
        get("/nothing-here", token).andExpect(status().isNotFound());
        get("/doctors/not-a-uuid/availability", token).andExpect(status().isBadRequest());
    }
}
