package com.smartclinic.scheduling.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The scheduling view of a doctor. Their login lives in the identity service. */
@Entity
@Table(schema = "scheduling", name = "doctors")
public class Doctor {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    /** Empty only for doctors created before staff logins existed. */
    @Column(unique = true, updatable = false)
    private UUID userId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String specialization;

    @Column(nullable = false)
    private BigDecimal consultationFee = BigDecimal.ZERO;

    @Column(nullable = false)
    private Boolean active = true;

    protected Doctor() {
    }

    public Doctor(UUID userId, String name) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.name = name;
        this.specialization = "General";
    }

    public void updateFromStaff(String name, boolean active) {
        this.name = name;
        this.active = active;
    }

    public void updateProfile(String specialization, BigDecimal consultationFee) {
        this.specialization = specialization;
        this.consultationFee = consultationFee;
    }

    public boolean isActive() {
        return active;
    }

    public UUID getId() {
        return id;
    }

    public UUID getClinicId() {
        return clinicId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getSpecialization() {
        return specialization;
    }

    public BigDecimal getConsultationFee() {
        return consultationFee;
    }
}
