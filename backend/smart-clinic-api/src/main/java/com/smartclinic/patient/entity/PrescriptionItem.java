package com.smartclinic.patient.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;
import java.util.UUID;

@Entity
@Table(schema = "patient", name = "prescription_items")
public class PrescriptionItem {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id", nullable = false)
    private Visit visit;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private String medicine;

    private String dose;

    private String frequency;

    private Integer days;

    private String instructions;

    protected PrescriptionItem() {
    }

    PrescriptionItem(Visit visit, int position, String medicine, String dose, String frequency, Integer days,
                     String instructions) {
        this.id = UUID.randomUUID();
        this.visit = visit;
        this.position = position;
        this.medicine = medicine;
        this.dose = dose;
        this.frequency = frequency;
        this.days = days;
        this.instructions = instructions;
    }

    public String getMedicine() {
        return medicine;
    }

    public String getDose() {
        return dose;
    }

    public String getFrequency() {
        return frequency;
    }

    public Integer getDays() {
        return days;
    }

    public String getInstructions() {
        return instructions;
    }
}
