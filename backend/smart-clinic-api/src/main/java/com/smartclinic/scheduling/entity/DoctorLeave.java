package com.smartclinic.scheduling.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(schema = "scheduling", name = "doctor_leaves")
public class DoctorLeave {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(nullable = false)
    private LocalDate fromDate;

    @Column(nullable = false)
    private LocalDate toDate;

    protected DoctorLeave() {
    }

    public DoctorLeave(Doctor doctor, LocalDate fromDate, LocalDate toDate) {
        this.id = UUID.randomUUID();
        this.doctor = doctor;
        this.fromDate = fromDate;
        this.toDate = toDate;
    }

    public UUID getId() {
        return id;
    }

    public LocalDate getFromDate() {
        return fromDate;
    }

    public LocalDate getToDate() {
        return toDate;
    }
}
