package com.smartclinic.billing.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(schema = "billing", name = "invoice_items")
public class InvoiceItem {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private BigDecimal amount;

    protected InvoiceItem() {
    }

    InvoiceItem(Invoice invoice, int position, String description, BigDecimal amount) {
        this.id = UUID.randomUUID();
        this.invoice = invoice;
        this.position = position;
        this.description = description;
        this.amount = amount;
    }

    public UUID getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
