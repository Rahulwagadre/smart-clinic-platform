package com.smartclinic.patient.entity;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(schema = "patient", name = "visits")
public class Visit {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    @Column(nullable = false, updatable = false)
    private UUID appointmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    /** The login of the treating doctor. Only this user may write in the visit. */
    @Column(updatable = false)
    private UUID doctorUserId;

    @Column(nullable = false)
    private String doctorName;

    @Column(nullable = false)
    private LocalDate visitDate;

    @Column(nullable = false)
    private LocalTime startTime;

    private String reason;

    @Column(name = "temperature_f")
    private BigDecimal temperatureF;

    private String bloodPressure;

    private Integer pulse;

    private BigDecimal weightKg;

    private String notes;

    private String diagnosis;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VisitStatus status = VisitStatus.OPEN;

    @OneToMany(mappedBy = "visit", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<PrescriptionItem> prescription = new ArrayList<>();

    @Version
    private long version;

    @Column(nullable = false, updatable = false)
    private UUID createdBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Visit() {
    }

    public Visit(UUID appointmentId, Patient patient, UUID doctorUserId, String doctorName, LocalDate visitDate,
                 LocalTime startTime, String reason) {
        this.id = UUID.randomUUID();
        this.appointmentId = appointmentId;
        this.patient = patient;
        this.doctorUserId = doctorUserId;
        this.doctorName = doctorName;
        this.visitDate = visitDate;
        this.startTime = startTime;
        this.reason = reason;
        this.createdBy = CurrentUser.get().userId();
        this.createdAt = this.updatedAt = Instant.now();
    }

    public void write(BigDecimal temperatureF, String bloodPressure, Integer pulse, BigDecimal weightKg,
                      String notes, String diagnosis) {
        requireOpen();
        this.temperatureF = temperatureF;
        this.bloodPressure = bloodPressure;
        this.pulse = pulse;
        this.weightKg = weightKg;
        this.notes = notes;
        this.diagnosis = diagnosis;
        this.prescription.clear();
        this.updatedAt = Instant.now();
    }

    public void prescribe(String medicine, String dose, String frequency, Integer days, String instructions) {
        requireOpen();
        prescription.add(new PrescriptionItem(this, prescription.size(), medicine, dose, frequency, days, instructions));
    }

    public void complete() {
        requireOpen();
        if (diagnosis == null || diagnosis.isBlank()) {
            throw ApiException.badRequest("DIAGNOSIS_MISSING", "Write a diagnosis before you complete the visit");
        }
        status = VisitStatus.COMPLETED;
        updatedAt = Instant.now();
    }

    private void requireOpen() {
        if (status != VisitStatus.OPEN) {
            throw ApiException.conflict("VISIT_COMPLETED", "This visit is completed and can no longer be changed");
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getClinicId() {
        return clinicId;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }

    public Patient getPatient() {
        return patient;
    }

    public UUID getDoctorUserId() {
        return doctorUserId;
    }

    public String getDoctorName() {
        return doctorName;
    }

    public LocalDate getVisitDate() {
        return visitDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public String getReason() {
        return reason;
    }

    public BigDecimal getTemperatureF() {
        return temperatureF;
    }

    public String getBloodPressure() {
        return bloodPressure;
    }

    public Integer getPulse() {
        return pulse;
    }

    public BigDecimal getWeightKg() {
        return weightKg;
    }

    public String getNotes() {
        return notes;
    }

    public String getDiagnosis() {
        return diagnosis;
    }

    public VisitStatus getStatus() {
        return status;
    }

    public List<PrescriptionItem> getPrescription() {
        return prescription;
    }
}
