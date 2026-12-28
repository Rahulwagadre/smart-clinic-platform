package com.smartclinic.billing.entity;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(schema = "billing", name = "invoices")
public class Invoice {

    /** The consultation fee is always the first line and cannot be removed. */
    private static final int FEE_POSITION = 0;

    @Id
    private UUID id;

    @TenantId
    @Column(name = "clinic_id", nullable = false, updatable = false)
    private UUID clinicId;

    @Column(nullable = false, updatable = false)
    private UUID appointmentId;

    /** Counts up from 1 in each clinic. */
    @Column(nullable = false, updatable = false)
    private long number;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id", nullable = false)
    private PatientRef patient;

    @Column(nullable = false)
    private String doctorName;

    @Column(nullable = false)
    private LocalDate visitDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceStatus status = InvoiceStatus.DRAFT;

    @Column(nullable = false)
    private BigDecimal total = BigDecimal.ZERO;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<InvoiceItem> items = new ArrayList<>();

    @OneToOne(mappedBy = "invoice", cascade = CascadeType.ALL)
    private Payment payment;

    /** Stops a payment and a new line, or two payments, from being saved at the same moment. */
    @Version
    private long version;

    @Column(nullable = false, updatable = false)
    private UUID createdBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Invoice() {
    }

    public Invoice(UUID appointmentId, long number, PatientRef patient, String doctorName, LocalDate visitDate,
                   BigDecimal consultationFee) {
        this.id = UUID.randomUUID();
        this.appointmentId = appointmentId;
        this.number = number;
        this.patient = patient;
        this.doctorName = doctorName;
        this.visitDate = visitDate;
        this.createdBy = CurrentUser.get().userId();
        this.createdAt = Instant.now();
        add(FEE_POSITION, "Consultation with " + doctorName, consultationFee);
    }

    public void addItem(String description, BigDecimal amount) {
        requireDraft();
        add(items.getLast().getPosition() + 1, description, amount);
    }

    public void removeItem(UUID itemId) {
        requireDraft();
        InvoiceItem item = items.stream().filter(candidate -> candidate.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Invoice line not found"));
        if (item.getPosition() == FEE_POSITION) {
            throw ApiException.conflict("FEE_IS_FIXED", "The consultation fee cannot be removed");
        }
        items.remove(item);
        total = total.subtract(item.getAmount());
        updatedAt = Instant.now();
    }

    /** {@code amount} is what the receptionist saw and collected. It must match the invoice as it is now. */
    public void pay(PaymentMethod method, BigDecimal amount) {
        requireDraft();
        if (amount.compareTo(total) != 0) {
            throw ApiException.conflict("AMOUNT_CHANGED", "The total is now " + total + ". Check it and try again.");
        }
        payment = new Payment(this, method);
        status = InvoiceStatus.PAID;
        updatedAt = Instant.now();
    }

    private void add(int position, String description, BigDecimal amount) {
        items.add(new InvoiceItem(this, position, description, amount));
        total = total.add(amount);
        updatedAt = Instant.now();
    }

    private void requireDraft() {
        if (status != InvoiceStatus.DRAFT) {
            throw ApiException.conflict("INVOICE_PAID", "This invoice is already paid and can no longer be changed");
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getClinicId() {
        return clinicId;
    }

    public long getNumber() {
        return number;
    }

    public PatientRef getPatient() {
        return patient;
    }

    public String getDoctorName() {
        return doctorName;
    }

    public LocalDate getVisitDate() {
        return visitDate;
    }

    public InvoiceStatus getStatus() {
        return status;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public List<InvoiceItem> getItems() {
        return items;
    }

    public Payment getPayment() {
        return payment;
    }
}
