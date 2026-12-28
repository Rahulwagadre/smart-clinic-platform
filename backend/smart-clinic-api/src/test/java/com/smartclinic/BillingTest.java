package com.smartclinic;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class BillingTest extends ApiTest {

    private TestClinic clinic;
    private TestVisit visit;
    private String invoice;

    @BeforeEach
    void completeAVisit() throws Exception {
        clinic = newClinic();
        visit = checkedInVisit(clinic);
        invoice = "/invoices/" + completeVisit(clinic, visit);
    }

    @Test
    void aCompletedVisitCreatesADraftInvoice() throws Exception {
        get(invoice, clinic.token())
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.patientName").value("Asha"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.total").value(500.0));
    }

    @Test
    void extraLinesChangeTheTotalUntilItIsPaid() throws Exception {
        addItem("Dressing", "150.50").andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(650.5));
        String dressing = read(addItem("Injection", "100"), "$.items[1].id");
        removeItem(dressing).andExpect(jsonPath("$.total").value(600.0));

        String fee = read(get(invoice, clinic.token()), "$.items[0].id");
        removeItem(fee).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FEE_IS_FIXED"));

        pay("500").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("AMOUNT_CHANGED"));
        pay("600").andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paymentMethod").value("UPI"));
        addItem("Late", "10").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVOICE_PAID"));
    }

    @Test
    void twentyPaymentsAtOnceAreRecordedOnce() throws Exception {
        List<Integer> statuses = inParallel(20, () -> pay("500").andReturn().getResponse().getStatus());

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(19);
        get("/invoices/summary" + thisMonth(), clinic.token()).andExpect(jsonPath("$.revenue").value(500.0));
    }

    @Test
    void visitsThatEndTogetherGetDifferentInvoiceNumbers() throws Exception {
        TestVisit second = checkIn(clinic, visit.doctor(), visit.doctorId(), visit.patientId(), "09:30");
        TestVisit third = checkIn(clinic, visit.doctor(), visit.doctorId(), visit.patientId(), "10:30");
        for (TestVisit open : List.of(second, third)) {
            put("/visits/" + open.visitId(), visit.doctor().token(), VISIT_NOTE).andExpect(status().isOk());
        }
        var visits = List.of(second, third).iterator();
        List<Integer> statuses = inParallel(2, () -> {
            TestVisit next;
            synchronized (visits) {
                next = visits.next();
            }
            return post("/visits/" + next.visitId() + "/complete", visit.doctor().token(), null)
                    .andReturn().getResponse().getStatus();
        });

        assertThat(statuses).containsOnly(200);
        List<Integer> numbers = read(get("/invoices", clinic.token()), "$.items[*].number");
        assertThat(numbers).containsExactly(3, 2, 1);
    }

    @Test
    void listCanShowOnlyUnpaidInvoices() throws Exception {
        pay("500").andExpect(status().isCreated());
        get("/invoices?status=DRAFT", clinic.token()).andExpect(jsonPath("$.total").value(0));
        get("/invoices?status=PAID", clinic.token()).andExpect(jsonPath("$.items[0].patientName").value("Asha"));
    }

    @Test
    void doctorsCannotOpenBillingAndOnlyAdminsSeeTotals() throws Exception {
        String receptionist = newStaff(clinic, "RECEPTIONIST").token();
        get("/invoices", visit.doctor().token()).andExpect(status().isForbidden());
        get(invoice, visit.doctor().token()).andExpect(status().isForbidden());
        get(invoice, receptionist).andExpect(status().isOk());
        get("/invoices/summary" + thisMonth(), receptionist).andExpect(status().isForbidden());
        get("/patients/summary" + thisMonth(), receptionist).andExpect(status().isForbidden());
        get("/appointments/summary?date=" + MONDAY, receptionist).andExpect(status().isForbidden());
    }

    @Test
    void theDashboardCountsTheDayAndTheMonth() throws Exception {
        checkIn(clinic, visit.doctor(), visit.doctorId(), visit.patientId(), "09:30");
        pay("500").andExpect(status().isCreated());

        get("/appointments/summary?date=" + MONDAY, clinic.token())
                .andExpect(jsonPath("$.COMPLETED").value(1))
                .andExpect(jsonPath("$.CHECKED_IN").value(1))
                .andExpect(jsonPath("$.BOOKED").value(0));
        get("/patients/summary" + thisMonth(), clinic.token()).andExpect(jsonPath("$.newPatients").value(1));
        get("/invoices/summary" + thisMonth(), clinic.token()).andExpect(jsonPath("$.revenue").value(500.0));
        get("/invoices/summary?month=2020-01&timezone=Asia/Kolkata", clinic.token()).andExpect(jsonPath("$.revenue").value(0));
        get("/invoices/summary?month=now&timezone=Mars", clinic.token()).andExpect(status().isBadRequest());
    }

    private static String thisMonth() {
        return "?timezone=Asia/Kolkata&month=" + YearMonth.now(TestClock.CLINIC_ZONE);
    }

    private ResultActions addItem(String description, String amount) throws Exception {
        return post(invoice + "/items", clinic.token(), """
                {"description": "%s", "amount": %s}
                """.formatted(description, amount));
    }

    private ResultActions removeItem(String itemId) throws Exception {
        return call(HttpMethod.DELETE, invoice + "/items/" + itemId, clinic.token(), null);
    }

    private ResultActions pay(String amount) throws Exception {
        return post(invoice + "/payments", clinic.token(), """
                {"method": "UPI", "amount": %s}
                """.formatted(amount));
    }
}
