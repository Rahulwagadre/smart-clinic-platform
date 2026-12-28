package com.smartclinic.billing.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;

import java.util.UUID;

/** A small copy of a patient, kept up to date by events from the patient module. */
@Entity(name = "BillingPatientRef")
@Table(schema = "billing", name = "patient_refs")
public class PatientRef {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String phone;

    protected PatientRef() {
    }

    public PatientRef(UUID id) {
        this.id = id;
    }

    public void update(String name, String phone) {
        this.name = name;
        this.phone = phone;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }
}
