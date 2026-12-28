package com.smartclinic;

import com.smartclinic.billing.repository.InvoiceRepository;
import com.smartclinic.notification.repository.NotificationRepository;
import com.smartclinic.patient.repository.PatientRepository;
import com.smartclinic.patient.repository.VisitRepository;
import com.smartclinic.scheduling.repository.AppointmentRepository;
import com.smartclinic.scheduling.repository.DoctorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import java.time.YearMonth;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Clinic A tries to reach clinic B's data through every endpoint. */
class TenantIsolationTest extends ApiTest {

    @Autowired
    DoctorRepository doctorRepository;
    @Autowired
    PatientRepository patientRepository;
    @Autowired
    AppointmentRepository appointmentRepository;
    @Autowired
    VisitRepository visitRepository;
    @Autowired
    InvoiceRepository invoiceRepository;
    @Autowired
    NotificationRepository notificationRepository;

    private TestClinic clinicA;
    private TestClinic clinicB;
    private String doctorOfB;
    private String patientOfB;
    private String openSlotOfB;
    private String appointmentOfB;

    @BeforeEach
    void createTwoClinics() throws Exception {
        clinicA = newClinic();
        clinicB = newClinic();
        doctorOfB = newDoctor(clinicB);
        patientOfB = newPatient(clinicB, "Patient of B");
        appointmentOfB = read(book(clinicB, slotAt(clinicB, doctorOfB, MONDAY, "09:00"), patientOfB)
                .andExpect(status().isCreated()), "$.id");
        openSlotOfB = slotAt(clinicB, doctorOfB, MONDAY, "09:30");
    }

    @Test
    void listsShowOnlyOwnRecords() throws Exception {
        for (String path : new String[]{"/doctors", "/staff", "/appointments?date=" + MONDAY,
                "/appointments?date=" + MONDAY + "&doctorId=" + doctorOfB}) {
            get(path, clinicA.token()).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        }
        get("/patients", clinicA.token()).andExpect(jsonPath("$.total").value(0));
        get("/patients?query=Patient", clinicA.token()).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void anotherClinicsRecordsLookMissing() throws Exception {
        String staffOfB = newStaff(clinicB, "RECEPTIONIST").id();
        String token = clinicA.token();
        String doctor = "/doctors/" + doctorOfB;
        String appointment = "/appointments/" + appointmentOfB;
        UUID any = UUID.randomUUID();

        get(doctor + "/slots?date=" + MONDAY, token).andExpect(status().isNotFound());
        get(doctor + "/availability", token).andExpect(status().isNotFound());
        get(doctor + "/leaves", token).andExpect(status().isNotFound());
        put(doctor, token, "{\"specialization\": \"X\", \"consultationFee\": 1}").andExpect(status().isNotFound());
        put(doctor + "/availability/MONDAY", token, HOURS).andExpect(status().isNotFound());
        call(HttpMethod.DELETE, doctor + "/availability/MONDAY", token, null).andExpect(status().isNotFound());
        post(doctor + "/leaves", token, "{\"fromDate\": \"%s\", \"toDate\": \"%s\"}".formatted(MONDAY, MONDAY))
                .andExpect(status().isNotFound());
        call(HttpMethod.DELETE, doctor + "/leaves/" + any, token, null).andExpect(status().isNotFound());

        get("/patients/" + patientOfB, token).andExpect(status().isNotFound());
        put("/patients/" + patientOfB, token, "{\"name\": \"X\", \"phone\": \"9000000000\"}").andExpect(status().isNotFound());

        for (String action : new String[]{"/cancel", "/check-in", "/no-show"}) {
            post(appointment + action, token, null).andExpect(status().isNotFound());
        }
        post(appointment + "/reschedule", token, "{\"slotId\": \"" + openSlotOfB + "\"}").andExpect(status().isNotFound());

        call(HttpMethod.PATCH, "/staff/" + staffOfB, token, "{\"name\": \"X\", \"active\": false}").andExpect(status().isNotFound());
        post("/staff/" + staffOfB + "/reset-password", token, null).andExpect(status().isNotFound());
    }

    @Test
    void visitsInvoicesAndNotificationsStayInTheirClinic() throws Exception {
        TestVisit visitOfB = checkedInVisit(clinicB);
        String doctorOfA = newStaff(clinicA, "DOCTOR").token();
        String receptionistOfA = newStaff(clinicA, "RECEPTIONIST").token();
        String visit = "/visits/" + visitOfB.visitId();
        put(visit, doctorOfA, VISIT_NOTE).andExpect(status().isNotFound());
        post(visit + "/complete", doctorOfA, null).andExpect(status().isNotFound());

        String invoiceOfB = completeVisit(clinicB, visitOfB);
        String invoice = "/invoices/" + invoiceOfB;
        String itemOfB = read(get(invoice, clinicB.token()), "$.items[0].id");
        get(visit, doctorOfA).andExpect(status().isNotFound());
        get("/visits/queue", doctorOfA).andExpect(jsonPath("$.length()").value(0));
        get("/patients/" + visitOfB.patientId() + "/visits", doctorOfA).andExpect(status().isNotFound());

        String token = clinicA.token();
        get("/invoices", token).andExpect(jsonPath("$.total").value(0));
        get(invoice, token).andExpect(status().isNotFound());
        post(invoice + "/items", token, "{\"description\": \"X\", \"amount\": 1}").andExpect(status().isNotFound());
        call(HttpMethod.DELETE, invoice + "/items/" + itemOfB, token, null).andExpect(status().isNotFound());
        post(invoice + "/payments", token, "{\"method\": \"CASH\", \"amount\": 500}").andExpect(status().isNotFound());

        String receptionistOfB = newStaff(clinicB, "RECEPTIONIST").token();
        String notificationOfB = read(get("/notifications", receptionistOfB), "$.items[0].id");
        get("/notifications", receptionistOfA).andExpect(jsonPath("$.items.length()").value(0));
        post("/notifications/" + notificationOfB + "/read", receptionistOfA, null).andExpect(status().isNotFound());

        post(invoice + "/payments", clinicB.token(), "{\"method\": \"CASH\", \"amount\": 500}").andExpect(status().isCreated());
        String month = "?timezone=Asia/Kolkata&month=" + YearMonth.now(TestClock.CLINIC_ZONE);
        get("/invoices/summary" + month, token).andExpect(jsonPath("$.revenue").value(0));
        get("/patients/summary" + month, token).andExpect(jsonPath("$.newPatients").value(0));
        get("/appointments/summary?date=" + MONDAY, token).andExpect(jsonPath("$.COMPLETED").value(0));
    }

    @Test
    void bookingCannotMixClinics() throws Exception {
        String patientOfA = newPatient(clinicA, "Patient of A");
        String slotOfA = slotAt(clinicA, newDoctor(clinicA), MONDAY, "09:00");

        book(clinicA, openSlotOfB, patientOfA).andExpect(status().isConflict());
        book(clinicA, slotOfA, patientOfB).andExpect(status().isNotFound());

        slots(clinicB, doctorOfB, MONDAY).andExpect(jsonPath("$[1].available").value(true));
    }

    @Test
    void settingsBelongToTheClinicInTheToken() throws Exception {
        put("/clinic-settings", clinicA.token(), "{\"slotDurationMinutes\": 15, \"bufferTimeMinutes\": 5}")
                .andExpect(status().isOk());

        get("/clinic-settings", clinicB.token()).andExpect(jsonPath("$.slotDurationMinutes").value(30));
        assertThat(slotAt(clinicB, doctorOfB, MONDAY, "09:30")).isEqualTo(openSlotOfB);
    }

    @Test
    void clinicIdInTheRequestBodyIsIgnored() throws Exception {
        String clinicIdOfB = read(get("/me", clinicB.token()), "$.clinicId");

        post("/patients", clinicA.token(), """
                {"clinicId": "%s", "name": "Intruder", "phone": "9000000000"}
                """.formatted(clinicIdOfB)).andExpect(status().isCreated());

        get("/patients", clinicB.token()).andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void codeRunningWithoutALoginSeesNoTenantData() {
        assertThat(doctorRepository.findAll()).isEmpty();
        assertThat(patientRepository.findAll()).isEmpty();
        assertThat(appointmentRepository.findAll()).isEmpty();
        assertThat(visitRepository.findAll()).isEmpty();
        assertThat(invoiceRepository.findAll()).isEmpty();
        assertThat(notificationRepository.findAll()).isEmpty();
        assertThat(doctorRepository.findById(UUID.fromString(doctorOfB))).isEmpty();
    }
}
