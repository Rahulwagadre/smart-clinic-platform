package com.smartclinic.notification.event;

import java.util.UUID;

public record InvoiceDrafted(UUID invoiceId, String patientName) {
}
