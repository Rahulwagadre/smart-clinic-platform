package com.smartclinic;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class OutboxTest extends ApiTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void oneVisitLeavesItsEventsInOrder() throws Exception {
        TestClinic clinic = newClinic();
        String invoiceId = completeVisit(clinic, checkedInVisit(clinic));
        post("/invoices/" + invoiceId + "/payments", clinic.token(), """
                {"method": "CASH", "amount": 500}
                """).andExpect(status().isCreated());

        assertThat(events(clinic, "event_type"))
                .containsExactly("AppointmentBooked", "AppointmentCheckedIn", "AppointmentCompleted", "InvoicePaid");
        assertThat(events(clinic, "topic"))
                .containsExactly("appointment.events", "appointment.events", "appointment.events", "billing.events");
        String booked = events(clinic, "payload").getFirst();
        assertThat(JsonPath.<String>read(booked, "$.patientName")).isEqualTo("Asha");
    }

    @Test
    void failedBookingsLeaveNoEvent() throws Exception {
        TestClinic clinic = newClinic();
        String slotId = slotAt(clinic, newDoctor(clinic), MONDAY, "09:00");
        String patientId = newPatient(clinic, "Asha");

        inParallel(20, () -> book(clinic, slotId, patientId).andReturn());

        assertThat(events(clinic, "event_type")).containsExactly("AppointmentBooked");
    }

    private List<String> events(TestClinic clinic, String column) throws Exception {
        String clinicId = read(get("/me", clinic.token()), "$.clinicId");
        return jdbc.queryForList("SELECT " + column + " FROM outbox_events WHERE clinic_id = ? ORDER BY id",
                String.class, UUID.fromString(clinicId));
    }
}
