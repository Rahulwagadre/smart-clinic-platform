package com.smartclinic;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NotificationTest extends ApiTest {

    @Test
    void everyoneHearsAboutWhatConcernsThem() throws Exception {
        TestClinic clinic = newClinic();
        String receptionist = newStaff(clinic, "RECEPTIONIST").token();
        TestVisit visit = checkedInVisit(clinic);

        String doctor = visit.doctor().token();
        get("/notifications", doctor)
                .andExpect(jsonPath("$.unread").value(2))
                .andExpect(jsonPath("$.items[0].text").value("Asha has arrived"))
                .andExpect(jsonPath("$.items[1].text").value("New appointment: Asha, 7 Jan at 09:00"));

        String invoiceId = completeVisit(clinic, visit);
        get("/notifications", receptionist).andExpect(jsonPath("$.items[0].text").value("Invoice ready for Asha"));

        post("/invoices/" + invoiceId + "/payments", receptionist, """
                {"method": "CASH", "amount": 500}
                """).andExpect(status().isCreated());
        get("/notifications", clinic.token())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].text").value("Asha paid ₹500.00 (invoice 1)"))
                .andExpect(jsonPath("$.items[0].link").value("/invoices/" + invoiceId));
    }

    @Test
    void theDoctorHearsAboutMovesAndCancellations() throws Exception {
        TestClinic clinic = newClinic();
        TestVisit visit = checkedInVisit(clinic);
        String appointment = read(book(clinic, slotAt(clinic, visit.doctorId(), MONDAY, "09:30"), visit.patientId()), "$.id");
        String newSlot = slotAt(clinic, visit.doctorId(), MONDAY, "10:30");

        post("/appointments/" + appointment + "/reschedule", clinic.token(), "{\"slotId\": \"" + newSlot + "\"}").andExpect(status().isOk());
        post("/appointments/" + appointment + "/cancel", clinic.token(), null).andExpect(status().isOk());

        get("/notifications", visit.doctor().token())
                .andExpect(jsonPath("$.items[0].text").value("Cancelled: Asha, 7 Jan at 10:30"))
                .andExpect(jsonPath("$.items[1].text").value("Moved: Asha to 7 Jan at 10:30"));
    }

    @Test
    void aNotificationIsReadOnlyByItsOwner() throws Exception {
        TestClinic clinic = newClinic();
        TestVisit visit = checkedInVisit(clinic);
        String doctor = visit.doctor().token();
        String id = read(get("/notifications", doctor), "$.items[0].id");

        post("/notifications/" + id + "/read", clinic.token(), null).andExpect(status().isNotFound());
        post("/notifications/" + id + "/read", newStaff(clinic, "DOCTOR").token(), null).andExpect(status().isNotFound());
        post("/notifications/" + id + "/read", doctor, null).andExpect(status().isNoContent());
        get("/notifications", doctor)
                .andExpect(jsonPath("$.unread").value(1))
                .andExpect(jsonPath("$.items[0].read").value(true));
    }
}
