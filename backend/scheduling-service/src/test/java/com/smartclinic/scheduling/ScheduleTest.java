package com.smartclinic.scheduling;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ScheduleTest extends ApiTest {

    private static final LocalDate TUESDAY = MONDAY.plusDays(1);

    @Autowired
    SessionFactory sessionFactory;

    private TestClinic clinic;
    private String doctorId;

    @BeforeEach
    void createDoctor() throws Exception {
        clinic = newClinic();
        doctorId = newDoctor(clinic);
    }

    @Test
    void slotsSkipTheBreakAndStayTheSame() throws Exception {
        List<String> first = read(slots(clinic, doctorId, TUESDAY).andExpect(status().isOk()), "$[*].id");
        List<String> second = read(slots(clinic, doctorId, TUESDAY), "$[*].id");

        assertThat(second).isEqualTo(first);
        assertThat(starts(TUESDAY)).containsExactly("09:00:00", "09:30:00", "10:30:00");
    }

    @Test
    void lookingAtADayNeedsFewQueriesHoweverManySlotsItHas() throws Exception {
        put("/clinic-settings", clinic.token(), """
                {"slotDurationMinutes": 5, "bufferTimeMinutes": 0}
                """).andExpect(status().isOk());
        slots(clinic, doctorId, TUESDAY).andExpect(jsonPath("$.length()").value(18));

        Statistics statistics = sessionFactory.getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        slots(clinic, doctorId, TUESDAY).andExpect(status().isOk());
        statistics.setStatisticsEnabled(false);

        assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(6);
    }

    @Test
    void timesThatHavePassedTodayAreNotAvailable() throws Exception {
        clock.set(MONDAY, "09:30");
        slots(clinic, doctorId, MONDAY)
                .andExpect(jsonPath("$[0].available").value(false))
                .andExpect(jsonPath("$[1].available").value(false))
                .andExpect(jsonPath("$[2].available").value(true));
    }

    @Test
    void onlyTheNextFourteenDaysCanBeOpened() throws Exception {
        slots(clinic, doctorId, MONDAY.plusDays(14)).andExpect(status().isOk());
        slots(clinic, doctorId, MONDAY.plusDays(15)).andExpect(status().isBadRequest());
        slots(clinic, doctorId, MONDAY.minusDays(1)).andExpect(status().isBadRequest());
    }

    @Test
    void newHoursReplaceOpenSlotsButKeepBookedOnes() throws Exception {
        book(clinic, slotAt(clinic, doctorId, TUESDAY, "09:30"), newPatient(clinic, "Asha")).andExpect(status().isCreated());

        put("/doctors/" + doctorId + "/availability/TUESDAY", clinic.token(), """
                {"startTime": "09:45", "endTime": "11:15"}
                """).andExpect(status().isOk());

        // 09:45 would overlap the booked 09:30 slot, so it is left out.
        assertThat(starts(TUESDAY)).containsExactly("09:30:00", "10:15:00", "10:45:00");
    }

    @Test
    void newSlotLengthAppliesToOpenDays() throws Exception {
        slots(clinic, doctorId, TUESDAY);
        put("/clinic-settings", clinic.token(), """
                {"slotDurationMinutes": 60, "bufferTimeMinutes": 0}
                """).andExpect(status().isOk());

        assertThat(starts(TUESDAY)).containsExactly("09:00:00");
    }

    @Test
    void dayOffAndLeaveHaveNoSlots() throws Exception {
        call(HttpMethod.DELETE, "/doctors/" + doctorId + "/availability/TUESDAY", clinic.token(), null)
                .andExpect(status().isNoContent());
        assertThat(starts(TUESDAY)).isEmpty();

        LocalDate wednesday = MONDAY.plusDays(2);
        String leaveId = read(leave(wednesday, wednesday).andExpect(status().isCreated()), "$.id");
        assertThat(starts(wednesday)).isEmpty();

        call(HttpMethod.DELETE, "/doctors/" + doctorId + "/leaves/" + leaveId, clinic.token(), null)
                .andExpect(status().isNoContent());
        assertThat(starts(wednesday)).hasSize(3);
    }

    @Test
    void leaveIsRefusedWhilePatientsAreBooked() throws Exception {
        String appointment = read(book(clinic, slotAt(clinic, doctorId, TUESDAY, "09:00"), newPatient(clinic, "Asha")), "$.id");
        leave(MONDAY, TUESDAY).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LEAVE_HAS_APPOINTMENTS"));

        post("/appointments/" + appointment + "/cancel", clinic.token(), null).andExpect(status().isOk());
        leave(MONDAY, TUESDAY).andExpect(status().isCreated());
        leave(TUESDAY, TUESDAY).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LEAVE_EXISTS"));
    }

    @Test
    void impossibleHoursAreRejected() throws Exception {
        String path = "/doctors/" + doctorId + "/availability/MONDAY";
        put(path, clinic.token(), """
                {"startTime": "11:00", "endTime": "09:00"}
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_HOURS"));
        put(path, clinic.token(), """
                {"startTime": "09:00", "endTime": "11:00", "breakStart": "10:00"}
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_BREAK"));
    }

    private org.springframework.test.web.servlet.ResultActions leave(LocalDate from, LocalDate to) throws Exception {
        return post("/doctors/" + doctorId + "/leaves", clinic.token(), """
                {"fromDate": "%s", "toDate": "%s"}
                """.formatted(from, to));
    }

    private List<String> starts(LocalDate date) throws Exception {
        return read(slots(clinic, doctorId, date).andExpect(status().isOk()), "$[*].startTime");
    }
}
