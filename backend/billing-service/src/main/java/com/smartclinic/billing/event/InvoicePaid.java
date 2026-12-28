package com.smartclinic.billing.event;

import java.math.BigDecimal;
import java.util.UUID;

public record InvoicePaid(UUID invoiceId, UUID clinicId, long number, String patientName, BigDecimal amount) {
}
