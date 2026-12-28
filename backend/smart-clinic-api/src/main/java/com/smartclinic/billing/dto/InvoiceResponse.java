package com.smartclinic.billing.dto;

import com.smartclinic.billing.entity.Invoice;
import com.smartclinic.billing.entity.InvoiceStatus;
import com.smartclinic.billing.entity.Payment;
import com.smartclinic.billing.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record InvoiceResponse(UUID id, long number, LocalDate visitDate, String patientName, String patientPhone,
                              String doctorName, InvoiceStatus status, List<Item> items, BigDecimal total,
                              PaymentMethod paymentMethod, Instant paidAt) {

    public record Item(UUID id, String description, BigDecimal amount) {
    }

    public static InvoiceResponse from(Invoice i) {
        Payment payment = i.getPayment();
        return new InvoiceResponse(i.getId(), i.getNumber(), i.getVisitDate(), i.getPatient().getName(),
                i.getPatient().getPhone(), i.getDoctorName(), i.getStatus(),
                i.getItems().stream().map(item -> new Item(item.getId(), item.getDescription(), item.getAmount())).toList(),
                i.getTotal(),
                payment == null ? null : payment.getMethod(),
                payment == null ? null : payment.getReceivedAt());
    }
}
