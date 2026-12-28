package com.smartclinic.billing.dto;

import com.smartclinic.billing.entity.Invoice;
import com.smartclinic.billing.entity.InvoiceStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InvoiceListItem(UUID id, long number, LocalDate visitDate, String patientName, String doctorName,
                              BigDecimal total, InvoiceStatus status) {

    public static InvoiceListItem from(Invoice i) {
        return new InvoiceListItem(i.getId(), i.getNumber(), i.getVisitDate(), i.getPatient().getName(),
                i.getDoctorName(), i.getTotal(), i.getStatus());
    }
}
