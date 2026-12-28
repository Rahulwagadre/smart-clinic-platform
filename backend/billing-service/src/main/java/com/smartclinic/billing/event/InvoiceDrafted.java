package com.smartclinic.billing.event;

import java.util.UUID;

public record InvoiceDrafted(UUID invoiceId, UUID clinicId, long number, String patientName) {
}
