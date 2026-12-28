package com.smartclinic.notification.service;

import com.smartclinic.billing.event.InvoicePaid;
import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.common.security.Role;
import com.smartclinic.notification.dto.NotificationsResponse;
import com.smartclinic.notification.entity.Notification;
import com.smartclinic.notification.repository.NotificationRepository;
import com.smartclinic.scheduling.event.AppointmentBooked;
import com.smartclinic.scheduling.event.AppointmentCancelled;
import com.smartclinic.scheduling.event.AppointmentCheckedIn;
import com.smartclinic.scheduling.event.AppointmentCompleted;
import com.smartclinic.scheduling.event.AppointmentMoved;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

@Service
public class NotificationService {

    private static final Limit LATEST = Limit.of(20);
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM 'at' HH:mm", Locale.ENGLISH);

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    @EventListener
    @Transactional
    public void on(AppointmentBooked event) {
        tellDoctor(event.doctorUserId(), "New appointment: " + event.patientName() + ", "
                + when(event.date(), event.startTime()), dayLink(event.date()));
    }

    @EventListener
    @Transactional
    public void on(AppointmentCancelled event) {
        tellDoctor(event.doctorUserId(), "Cancelled: " + event.patientName() + ", "
                + when(event.date(), event.startTime()), dayLink(event.date()));
    }

    @EventListener
    @Transactional
    public void on(AppointmentMoved event) {
        String newTime = when(event.date(), event.startTime());
        tellDoctor(event.doctorUserId(), "Moved: " + event.patientName() + " to " + newTime, dayLink(event.date()));
        if (event.oldDoctorUserId() != null && !event.oldDoctorUserId().equals(event.doctorUserId())) {
            tellDoctor(event.oldDoctorUserId(), event.patientName() + " was moved to another doctor", "/appointments");
        }
    }

    @EventListener
    @Transactional
    public void on(AppointmentCheckedIn event) {
        tellDoctor(event.doctorUserId(), event.patientName() + " has arrived", "/queue");
    }

    @EventListener
    @Transactional
    public void on(AppointmentCompleted event) {
        repository.save(Notification.forRole(Role.RECEPTIONIST,
                "Invoice ready for " + event.patientName(), "/invoices"));
    }

    @EventListener
    @Transactional
    public void on(InvoicePaid event) {
        repository.save(Notification.forRole(Role.CLINIC_ADMIN,
                event.patientName() + " paid ₹" + event.amount().toPlainString() + " (invoice " + event.number() + ")",
                "/invoices/" + event.invoiceId()));
    }

    @Transactional(readOnly = true)
    public NotificationsResponse latest() {
        CurrentUser user = CurrentUser.get();
        return new NotificationsResponse(repository.countUnread(user.userId(), user.role()),
                repository.findLatest(user.userId(), user.role(), LATEST).stream()
                        .map(NotificationsResponse.Item::from).toList());
    }

    @Transactional
    public void markRead(UUID id) {
        CurrentUser user = CurrentUser.get();
        repository.findVisible(id, user.userId(), user.role())
                .orElseThrow(() -> ApiException.notFound("Notification not found"))
                .markRead();
    }

    private void tellDoctor(UUID doctorUserId, String text, String link) {
        if (doctorUserId != null) {
            repository.save(Notification.forUser(doctorUserId, text, link));
        }
    }

    private static String when(LocalDate date, LocalTime time) {
        return WHEN.format(date.atTime(time));
    }

    private static String dayLink(LocalDate date) {
        return "/appointments?date=" + date;
    }
}
