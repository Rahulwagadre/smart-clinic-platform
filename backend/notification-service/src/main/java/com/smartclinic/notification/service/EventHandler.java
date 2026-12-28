package com.smartclinic.notification.service;

import com.smartclinic.common.messaging.IncomingEvent;
import com.smartclinic.common.security.Role;
import com.smartclinic.notification.entity.Notification;
import com.smartclinic.notification.event.AppointmentBooked;
import com.smartclinic.notification.event.AppointmentCancelled;
import com.smartclinic.notification.event.AppointmentCheckedIn;
import com.smartclinic.notification.event.AppointmentMoved;
import com.smartclinic.notification.event.InvoiceDrafted;
import com.smartclinic.notification.event.InvoicePaid;
import com.smartclinic.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/** Turns events into alerts. {@code EventReceiver} has already opened the transaction. */
@Service
public class EventHandler {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM 'at' HH:mm", Locale.ENGLISH);

    private final NotificationRepository repository;
    private final JsonMapper json;

    public EventHandler(NotificationRepository repository, JsonMapper json) {
        this.repository = repository;
        this.json = json;
    }

    public void handle(IncomingEvent incoming) {
        String payload = incoming.payload();
        Instant time = incoming.time();
        switch (incoming.type()) {
            case "AppointmentBooked" -> {
                var event = json.readValue(payload, AppointmentBooked.class);
                tellDoctor(event.doctorUserId(), "New appointment: " + event.patientName() + ", "
                        + when(event.date(), event.startTime()), dayLink(event.date()), time);
            }
            case "AppointmentCancelled" -> {
                var event = json.readValue(payload, AppointmentCancelled.class);
                tellDoctor(event.doctorUserId(), "Cancelled: " + event.patientName() + ", "
                        + when(event.date(), event.startTime()), dayLink(event.date()), time);
            }
            case "AppointmentMoved" -> {
                var event = json.readValue(payload, AppointmentMoved.class);
                tellDoctor(event.doctorUserId(), "Moved: " + event.patientName() + " to "
                        + when(event.date(), event.startTime()), dayLink(event.date()), time);
                if (event.oldDoctorUserId() != null && !event.oldDoctorUserId().equals(event.doctorUserId())) {
                    tellDoctor(event.oldDoctorUserId(), event.patientName() + " was moved to another doctor",
                            "/appointments", time);
                }
            }
            case "AppointmentCheckedIn" -> {
                var event = json.readValue(payload, AppointmentCheckedIn.class);
                tellDoctor(event.doctorUserId(), event.patientName() + " has arrived", "/queue", time);
            }
            case "InvoiceDrafted" -> {
                var event = json.readValue(payload, InvoiceDrafted.class);
                repository.save(Notification.forRole(Role.RECEPTIONIST,
                        "Invoice ready for " + event.patientName(), "/invoices/" + event.invoiceId(), time));
            }
            case "InvoicePaid" -> {
                var event = json.readValue(payload, InvoicePaid.class);
                repository.save(Notification.forRole(Role.CLINIC_ADMIN, event.patientName() + " paid ₹"
                        + event.amount().toPlainString() + " (invoice " + event.number() + ")",
                        "/invoices/" + event.invoiceId(), time));
            }
            case "DemoClinicReset" -> repository.deleteAllOfClinic(incoming.clinicId());
            default -> {
                // Meant for other services.
            }
        }
    }

    /** A doctor without a login has nobody to tell. */
    private void tellDoctor(UUID doctorUserId, String text, String link, Instant time) {
        if (doctorUserId != null) {
            repository.save(Notification.forUser(doctorUserId, text, link, time));
        }
    }

    private static String when(LocalDate date, LocalTime time) {
        return WHEN.format(date.atTime(time));
    }

    private static String dayLink(LocalDate date) {
        return "/appointments?date=" + date;
    }
}
