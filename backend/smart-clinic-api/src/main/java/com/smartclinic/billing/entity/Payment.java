package com.smartclinic.billing.entity;

import com.smartclinic.common.security.CurrentUser;
import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One payment settles the whole invoice. */
@Entity
@Table(schema = "billing", name = "payments")
public class Payment {

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Column(nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod method;

    @Column(nullable = false)
    private UUID receivedBy;

    @Column(nullable = false)
    private Instant receivedAt;

    protected Payment() {
    }

    Payment(Invoice invoice, PaymentMethod method) {
        this.id = UUID.randomUUID();
        this.invoice = invoice;
        this.amount = invoice.getTotal();
        this.method = method;
        this.receivedBy = CurrentUser.get().userId();
        this.receivedAt = Instant.now();
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
