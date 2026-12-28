package com.smartclinic;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ScheduleTest extends ApiTest {

    private TestClinic clinic;
    private String doctorId;

    @BeforeEach
    void createClinic() throws Exception {
        clinic = newClinic();
        doctorId = newDoctor(clinic);
    }

    @Test
    void slotsSkipTheBreakAndAreNotDuplicated() throws Exception {
        saveSettings(clinic, 30);
        saveMondayHours(clinic, doctorId);
        String path = "/doctors/" + doctorId + "/slots?date=" + MONDAY;

        List<String> first = read(post(path, clinic.token(), null).andExpect(status().isOk()), "$[*].id");
        List<String> second = read(post(path, clinic.token(), null).andExpect(status().isOk()), "$[*].id");
        List<String> starts = read(get(path, clinic.token()).andExpect(status().isOk()), "$[*].startTime");

        assertThat(second).isEqualTo(first);
        assertThat(starts).containsExactly("09:00:00", "09:30:00", "10:30:00");
    }

    @Test
    void savingHoursAgainReplacesThem() throws Exception {
        saveMondayHours(clinic, doctorId);
        saveMondayHours(clinic, doctorId);

        get("/doctors/" + doctorId + "/availability", clinic.token()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void dayOffAndMissingSettingsAreExplained() throws Exception {
        saveMondayHours(clinic, doctorId);
        post("/doctors/" + doctorId + "/slots?date=" + MONDAY, clinic.token(), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Clinic settings have not been saved yet"));

        saveSettings(clinic, 30);
        post("/doctors/" + doctorId + "/slots?date=2030-01-08", clinic.token(), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DOCTOR_NOT_AVAILABLE"));
    }

    @Test
    void impossibleHoursAreRejected() throws Exception {
        String path = "/doctors/" + doctorId + "/availability";
        put(path, clinic.token(), """
                {"dayOfWeek": "MONDAY", "startTime": "11:00", "endTime": "09:00"}
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_HOURS"));
        put(path, clinic.token(), """
                {"dayOfWeek": "MONDAY", "startTime": "09:00", "endTime": "11:00", "breakStart": "10:00"}
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_BREAK"));
    }
}
