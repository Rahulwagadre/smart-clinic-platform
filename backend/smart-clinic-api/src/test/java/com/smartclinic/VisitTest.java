package com.smartclinic;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class VisitTest extends ApiTest {

    private TestClinic clinic;
    private TestVisit visit;

    @BeforeEach
    void checkPatientIn() throws Exception {
        clinic = newClinic();
        visit = checkedInVisit(clinic);
    }

    @Test
    void queueFollowsTheAppointmentTimes() throws Exception {
        TestVisit later = checkIn(clinic, visit.doctor(), visit.doctorId(), newPatient(clinic, "Vikram"), "10:30");
        checkIn(clinic, visit.doctor(), visit.doctorId(), newPatient(clinic, "Meera"), "09:30");

        get("/visits/queue", visit.doctor().token())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].patientName").value("Asha"))
                .andExpect(jsonPath("$[0].reason").value("Fever"))
                .andExpect(jsonPath("$[1].patientName").value("Meera"))
                .andExpect(jsonPath("$[2].visitId").value(later.visitId()));
    }

    @Test
    void theNoteCanBeSavedAgainUntilTheVisitIsCompleted() throws Exception {
        String path = "/visits/" + visit.visitId();
        String token = visit.doctor().token();
        put(path, token, VISIT_NOTE).andExpect(status().isOk());
        put(path, token, """
                {"diagnosis": "Flu", "prescription": [{"medicine": "Rest"}]}
                """).andExpect(status().isOk());
        get(path, token)
                .andExpect(jsonPath("$.diagnosis").value("Flu"))
                .andExpect(jsonPath("$.pulse").isEmpty())
                .andExpect(jsonPath("$.prescription.length()").value(1));

        post(path + "/complete", token, null).andExpect(jsonPath("$.status").value("COMPLETED"));

        put(path, token, VISIT_NOTE).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VISIT_COMPLETED"));
        post(path + "/complete", token, null).andExpect(status().isConflict());
        get("/visits/queue", token).andExpect(jsonPath("$.length()").value(0));
        get("/appointments?date=" + MONDAY, clinic.token()).andExpect(jsonPath("$[0].status").value("COMPLETED"));
    }

    @Test
    void aVisitNeedsADiagnosis() throws Exception {
        post("/visits/" + visit.visitId() + "/complete", visit.doctor().token(), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DIAGNOSIS_MISSING"));
        get("/appointments?date=" + MONDAY, clinic.token()).andExpect(jsonPath("$[0].status").value("CHECKED_IN"));
    }

    @Test
    void otherDoctorsReadOnlyCompletedVisits() throws Exception {
        String other = newStaff(clinic, "DOCTOR").token();
        String path = "/visits/" + visit.visitId();
        get(path, other).andExpect(status().isNotFound());
        put(path, other, VISIT_NOTE).andExpect(status().isNotFound());
        post(path + "/complete", other, null).andExpect(status().isNotFound());

        completeVisit(visit);

        get(path, other).andExpect(status().isOk());
        get("/patients/" + visit.patientId() + "/visits", other)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].prescription[0].medicine").value("Paracetamol 500 mg"));
    }

    @Test
    void medicalNotesAreClosedToTheFrontDeskAndAdmin() throws Exception {
        String receptionist = newStaff(clinic, "RECEPTIONIST").token();
        for (String token : new String[]{receptionist, clinic.token()}) {
            get("/visits/queue", token).andExpect(status().isForbidden());
            get("/visits/" + visit.visitId(), token).andExpect(status().isForbidden());
            get("/patients/" + visit.patientId() + "/visits", token).andExpect(status().isForbidden());
        }
    }

    @Test
    void impossibleVitalsAreRejected() throws Exception {
        put("/visits/" + visit.visitId(), visit.doctor().token(), """
                {"temperatureF": 37, "bloodPressure": "high", "pulse": 5, "prescription": [{"medicine": " "}]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(4));
    }

    @Test
    void theDashboardCountsTheDayAndTheMonth() throws Exception {
        completeVisit(visit);
        checkIn(clinic, visit.doctor(), visit.doctorId(), visit.patientId(), "09:30");
        String receptionist = newStaff(clinic, "RECEPTIONIST").token();
        String month = "?timezone=Asia/Kolkata&month=" + YearMonth.now(TestClock.CLINIC_ZONE);

        get("/appointments/summary?date=" + MONDAY, clinic.token())
                .andExpect(jsonPath("$.COMPLETED").value(1))
                .andExpect(jsonPath("$.CHECKED_IN").value(1))
                .andExpect(jsonPath("$.BOOKED").value(0));
        get("/patients/summary" + month, clinic.token()).andExpect(jsonPath("$.newPatients").value(1));
        get("/patients/summary?month=now&timezone=Mars", clinic.token()).andExpect(status().isBadRequest());
        get("/patients/summary" + month, receptionist).andExpect(status().isForbidden());
        get("/appointments/summary?date=" + MONDAY, receptionist).andExpect(status().isForbidden());
    }
}
