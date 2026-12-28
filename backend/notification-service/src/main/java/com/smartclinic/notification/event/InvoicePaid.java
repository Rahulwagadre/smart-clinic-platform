package com.smartclinic.notification.event;

import java.math.BigDecimal;
import java.util.UUID;

public record InvoicePaid(UUID invoiceId, long number, String patientName, BigDecimal amount) {
}
