package com.smartclinic.scheduling.entity;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(schema = "scheduling", name = "appointments")
public class Appointment {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    /** Empty after a cancellation, so the time can be booked again. */
    private UUID slotId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id", nullable = false)
    private PatientRef patient;

    @Column(nullable = false)
    private LocalDate appointmentDate;

    @Column(nullable = false)
    private LocalTime startTime;

    @Column(nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AppointmentStatus status = AppointmentStatus.BOOKED;

    private String reason;

    /** The fee at the time of booking. Later price changes do not affect it. */
    @Column(nullable = false)
    private BigDecimal consultationFee;

    /** Makes the second of two simultaneous changes fail instead of overwriting the first. */
    @Version
    private long version;

    @Column(nullable = false, updatable = false)
    private UUID createdBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Appointment() {
    }

    public Appointment(AppointmentSlot slot, PatientRef patient, String reason) {
        this.id = UUID.randomUUID();
        this.patient = patient;
        this.reason = reason;
        this.createdBy = CurrentUser.get().userId();
        this.createdAt = this.updatedAt = Instant.now();
        useSlot(slot);
    }

    public void moveTo(AppointmentSlot slot) {
        requireBooked("moved");
        useSlot(slot);
        updatedAt = Instant.now();
    }

    public void cancel() {
        requireBooked("cancelled");
        slotId = null;
        change(AppointmentStatus.CANCELLED);
    }

    public void checkIn(LocalDate today) {
        requireBooked("checked in");
        if (!appointmentDate.equals(today)) {
            throw ApiException.conflict("NOT_TODAY", "Patients can only be checked in on the day of the appointment");
        }
        change(AppointmentStatus.CHECKED_IN);
    }

    public void markNoShow(LocalDate today) {
        requireBooked("marked as a no-show");
        if (appointmentDate.isAfter(today)) {
            throw ApiException.conflict("NOT_YET", "This appointment is still in the future");
        }
        change(AppointmentStatus.NO_SHOW);
    }

    public void complete() {
        if (status != AppointmentStatus.CHECKED_IN) {
            throw ApiException.conflict("WRONG_STATUS", "Only a checked-in appointment can be completed");
        }
        change(AppointmentStatus.COMPLETED);
    }

    private void useSlot(AppointmentSlot slot) {
        slotId = slot.getId();
        doctor = slot.getDoctor();
        appointmentDate = slot.getSlotDate();
        startTime = slot.getStartTime();
        endTime = slot.getEndTime();
        consultationFee = slot.getDoctor().getConsultationFee();
    }

    private void change(AppointmentStatus newStatus) {
        status = newStatus;
        updatedAt = Instant.now();
    }

    private void requireBooked(String action) {
        if (status != AppointmentStatus.BOOKED) {
            throw ApiException.conflict("WRONG_STATUS",
                    "Only a booked appointment can be " + action + ". This one is " + status + ".");
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getClinicId() {
        return clinicId;
    }

    public UUID getSlotId() {
        return slotId;
    }

    public Doctor getDoctor() {
        return doctor;
    }

    public PatientRef getPatient() {
        return patient;
    }

    public LocalDate getAppointmentDate() {
        return appointmentDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public BigDecimal getConsultationFee() {
        return consultationFee;
    }
}
