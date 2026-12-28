package com.smartclinic;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PatientTest extends ApiTest {

    @Test
    void patientsAreFoundByPartOfNameOrPhone() throws Exception {
        TestClinic clinic = newClinic();
        newPatient(clinic, "Asha Patil");
        newPatient(clinic, "Vikram Shah");

        get("/patients?query=PATIL", clinic.token())
                .andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].name").value("Asha Patil"));
        get("/patients?query=90000", clinic.token()).andExpect(jsonPath("$.total").value(2));
        get("/patients?query=%25", clinic.token()).andExpect(jsonPath("$.total").value(0));
        get("/patients?size=1&page=1", clinic.token())
                .andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].name").value("Vikram Shah"));
        get("/patients?size=1000", clinic.token()).andExpect(status().isBadRequest());
    }

    @Test
    void aCorrectedNameShowsOnTheAppointment() throws Exception {
        TestClinic clinic = newClinic();
        String patientId = newPatient(clinic, "Asa");
        book(clinic, slotAt(clinic, newDoctor(clinic), MONDAY, "09:00"), patientId).andExpect(status().isCreated());

        put("/patients/" + patientId, clinic.token(), """
                {"name": "Asha", "phone": "9000000003", "dateOfBirth": "1990-05-01", "gender": "FEMALE"}
                """).andExpect(status().isOk());

        get("/appointments?date=" + MONDAY, clinic.token())
                .andExpect(jsonPath("$[0].patientName").value("Asha"))
                .andExpect(jsonPath("$[0].patientPhone").value("9000000003"));
    }

    @Test
    void wrongDetailsAreRejected() throws Exception {
        post("/patients", newClinic().token(), """
                {"name": " ", "phone": "abc", "dateOfBirth": "2999-01-01"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(3));
    }
}
