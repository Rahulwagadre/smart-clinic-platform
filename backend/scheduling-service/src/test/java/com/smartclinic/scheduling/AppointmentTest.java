package com.smartclinic.scheduling;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AppointmentTest extends ApiTest {

    private static final LocalDate TUESDAY = MONDAY.plusDays(1);

    private TestClinic clinic;
    private String doctorId;
    private String patientId;

    @BeforeEach
    void createClinicData() throws Exception {
        clinic = newClinic();
        doctorId = newDoctor(clinic);
        patientId = newPatient(clinic, "Asha");
    }

    @Test
    void fiftyPeopleBookOneSlotAndExactlyOneGetsIt() throws Exception {
        String slotId = slotAt(clinic, doctorId, MONDAY, "09:00");

        List<Integer> statuses = inParallel(50, () -> book(clinic, slotId, patientId).andReturn().getResponse().getStatus());

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(49);
        get("/appointments?date=" + MONDAY, clinic.token()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void openingANewDayInParallelCreatesEachSlotOnce() throws Exception {
        List<Integer> statuses = inParallel(20, () -> slots(clinic, doctorId, TUESDAY).andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnly(200);
        slots(clinic, doctorId, TUESDAY).andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void cancellingOpensTheSlotAgain() throws Exception {
        String appointment = bookAt(MONDAY, "09:00");
        slots(clinic, doctorId, MONDAY).andExpect(jsonPath("$[0].available").value(false));

        action(appointment, "cancel").andExpect(jsonPath("$.status").value("CANCELLED"));

        slots(clinic, doctorId, MONDAY).andExpect(jsonPath("$[0].available").value(true));
        bookAt(MONDAY, "09:00");
        action(appointment, "check-in").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("WRONG_STATUS"));
    }

    @Test
    void reschedulingMovesTheAppointmentAndFreesTheOldTime() throws Exception {
        String appointment = bookAt(MONDAY, "09:00");
        String taken = bookAt(TUESDAY, "09:00");
        String takenSlot = slotAt(clinic, doctorId, TUESDAY, "09:00");

        reschedule(appointment, takenSlot).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SLOT_TAKEN"));
        reschedule(appointment, slotAt(clinic, doctorId, TUESDAY, "09:30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(appointment))
                .andExpect(jsonPath("$.date").value(TUESDAY.toString()))
                .andExpect(jsonPath("$.startTime").value("09:30:00"));

        assertThat(taken).isNotEqualTo(appointment);
        slots(clinic, doctorId, MONDAY).andExpect(jsonPath("$[0].available").value(true));
        get("/appointments?date=" + MONDAY, clinic.token()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void checkInIsOnlyForTodayAndHappensOnce() throws Exception {
        String appointment = bookAt(TUESDAY, "09:00");
        action(appointment, "check-in").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_TODAY"));
        action(appointment, "no-show").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_YET"));

        clock.set(TUESDAY, "08:55");
        action(appointment, "check-in").andExpect(jsonPath("$.status").value("CHECKED_IN"));
        action(appointment, "check-in").andExpect(status().isConflict());
        action(appointment, "cancel").andExpect(status().isConflict());
    }

    @Test
    void twoPeopleChangingOneAppointmentCannotBothSucceed() throws Exception {
        String appointment = bookAt(MONDAY, "09:00");

        List<Integer> statuses = inParallel(10, () -> action(appointment, "check-in").andReturn().getResponse().getStatus());

        assertThat(statuses).filteredOn(status -> status == 200).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(9);
    }

    @Test
    void pastTimesCannotBeBooked() throws Exception {
        String slotId = slotAt(clinic, doctorId, MONDAY, "09:00");
        clock.set(MONDAY, "09:01");

        book(clinic, slotId, patientId).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SLOT_IN_PAST"));
    }

    @Test
    void theFeeIsFixedAtBooking() throws Exception {
        setFee(500);
        bookAt(MONDAY, "09:00");
        setFee(800);

        get("/appointments?date=" + MONDAY, clinic.token()).andExpect(jsonPath("$[0].consultationFee").value(500.0));
    }

    @Test
    void aDoctorSeesOnlyTheirOwnDay() throws Exception {
        bookAt(MONDAY, "09:00");
        String otherDoctor = newStaff(clinic, "DOCTOR").token();

        get("/appointments?date=" + MONDAY + "&doctorId=" + doctorId, otherDoctor)
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        post("/appointments", otherDoctor, """
                {"slotId": "%s", "patientId": "%s"}
                """.formatted(slotAt(clinic, doctorId, MONDAY, "09:30"), patientId)).andExpect(status().isForbidden());
    }

    private void setFee(int fee) throws Exception {
        put("/doctors/" + doctorId, clinic.token(), """
                {"specialization": "General", "consultationFee": %d}
                """.formatted(fee)).andExpect(status().isOk());
    }

    private String bookAt(LocalDate date, String time) throws Exception {
        return read(book(clinic, slotAt(clinic, doctorId, date, time), patientId).andExpect(status().isCreated()), "$.id");
    }

    private ResultActions action(String appointmentId, String action) throws Exception {
        return post("/appointments/" + appointmentId + "/" + action, clinic.token(), null);
    }

    private ResultActions reschedule(String appointmentId, String slotId) throws Exception {
        return post("/appointments/" + appointmentId + "/reschedule", clinic.token(), "{\"slotId\": \"" + slotId + "\"}");
    }

    @Test
    void aFinishedVisitCompletesTheAppointmentAndTheDashboardCountsIt() throws Exception {
        TestVisit visit = checkedInVisit(clinic);
        completeVisit(clinic, visit);
        String receptionist = newStaff(clinic, "RECEPTIONIST").token();

        get("/appointments/summary?date=" + MONDAY, clinic.token())
                .andExpect(jsonPath("$.COMPLETED").value(1)).andExpect(jsonPath("$.BOOKED").value(0));
        get("/appointments/summary?date=" + MONDAY, receptionist).andExpect(status().isForbidden());
    }

    @Test
    void aCorrectedNameShowsOnTheAppointment() throws Exception {
        bookAt(MONDAY, "09:00");
        receive(clinic, "PatientSaved", """
                {"patientId": "%s", "name": "Asha Patil", "phone": "9000000003"}
                """.formatted(patientId));

        get("/appointments?date=" + MONDAY, clinic.token())
                .andExpect(jsonPath("$[0].patientName").value("Asha Patil"))
                .andExpect(jsonPath("$[0].patientPhone").value("9000000003"));
    }
}
