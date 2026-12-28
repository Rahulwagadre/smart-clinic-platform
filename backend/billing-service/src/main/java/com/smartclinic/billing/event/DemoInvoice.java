package com.smartclinic.billing.event;

import com.smartclinic.billing.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A made-up invoice for a demo clinic. It is unpaid when there is no payment method. */
public record DemoInvoice(UUID appointmentId, UUID patientId, String patientName, String patientPhone,
                          String doctorName, LocalDate date, BigDecimal consultationFee, String extraCharge,
                          BigDecimal extraAmount, PaymentMethod paymentMethod, UUID receivedBy, Instant time,
                          boolean sendAlert) {
}
