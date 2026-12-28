package com.smartclinic.billing.service;

import com.smartclinic.billing.entity.Invoice;
import com.smartclinic.billing.entity.PatientRef;
import com.smartclinic.billing.event.AppointmentCompleted;
import com.smartclinic.billing.event.DemoInvoice;
import com.smartclinic.billing.event.InvoiceDrafted;
import com.smartclinic.billing.event.InvoicePaid;
import com.smartclinic.billing.event.PatientSaved;
import com.smartclinic.billing.repository.DemoCleanup;
import com.smartclinic.billing.repository.InvoiceNumbers;
import com.smartclinic.billing.repository.InvoiceRepository;
import com.smartclinic.billing.repository.PatientRefRepository;
import com.smartclinic.common.messaging.IncomingEvent;
import com.smartclinic.common.messaging.Outbox;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import java.util.UUID;

/** Reacts to events of other services. {@code EventReceiver} has already opened the transaction. */
@Service
public class BillingEventHandler {

    private final InvoiceRepository invoices;
    private final InvoiceNumbers invoiceNumbers;
    private final PatientRefRepository patients;
    private final DemoCleanup demoCleanup;
    private final Outbox outbox;
    private final JsonMapper json;

    public BillingEventHandler(InvoiceRepository invoices, InvoiceNumbers invoiceNumbers, PatientRefRepository patients,
                               DemoCleanup demoCleanup, Outbox outbox, JsonMapper json) {
        this.invoices = invoices;
        this.invoiceNumbers = invoiceNumbers;
        this.patients = patients;
        this.demoCleanup = demoCleanup;
        this.outbox = outbox;
        this.json = json;
    }

    public void handle(IncomingEvent event) {
        switch (event.type()) {
            case "PatientSaved" -> save(json.readValue(event.payload(), PatientSaved.class));
            case "AppointmentCompleted" -> draft(event, json.readValue(event.payload(), AppointmentCompleted.class));
            case "DemoClinicReset" -> demoCleanup.deleteAllOfClinic(event.clinicId());
            case "DemoInvoice" -> create(event.clinicId(), json.readValue(event.payload(), DemoInvoice.class));
            default -> {
                // Meant for other services.
            }
        }
    }

    private void save(PatientSaved event) {
        PatientRef patient = patients.findById(event.patientId()).orElseGet(() -> new PatientRef(event.patientId()));
        patient.update(event.name(), event.phone());
        patients.save(patient);
    }

    private void draft(IncomingEvent event, AppointmentCompleted completed) {
        PatientRef patient = findOrAdd(completed.patientId(), completed.patientName(), completed.patientPhone());
        Invoice invoice = invoices.save(new Invoice(completed.appointmentId(), invoiceNumbers.next(event.clinicId()),
                patient, completed.doctorName(), completed.date(), completed.consultationFee(), event.time()));
        outbox.save(Topics.BILLING, invoice.getId(), event.clinicId(), drafted(event.clinicId(), invoice));
    }

    /**
     * Patients and appointments travel in different topics, so an appointment can arrive before its patient.
     * A patient who is already known is left alone, because PatientSaved carries the newest name.
     */
    private PatientRef findOrAdd(UUID id, String name, String phone) {
        return patients.findById(id).orElseGet(() -> {
            PatientRef patient = new PatientRef(id);
            patient.update(name, phone);
            return patients.save(patient);
        });
    }

    private void create(UUID clinicId, DemoInvoice demo) {
        PatientRef patient = findOrAdd(demo.patientId(), demo.patientName(), demo.patientPhone());
        Invoice invoice = new Invoice(demo.appointmentId(), invoiceNumbers.next(clinicId), patient, demo.doctorName(),
                demo.date(), demo.consultationFee(), demo.time());
        if (demo.extraCharge() != null) {
            invoice.addItem(demo.extraCharge(), demo.extraAmount());
        }
        if (demo.paymentMethod() != null) {
            invoice.pay(demo.paymentMethod(), invoice.getTotal(), demo.receivedBy(), demo.time());
        }
        invoices.save(invoice);
        if (demo.sendAlert()) {
            // Same topic and key as the reset, so the alert cannot arrive before the old ones are deleted.
            outbox.save(Topics.DEMO, clinicId, clinicId, demo.paymentMethod() == null
                    ? drafted(clinicId, invoice)
                    : new InvoicePaid(invoice.getId(), clinicId, invoice.getNumber(), patient.getName(), invoice.getTotal()));
        }
    }

    private static InvoiceDrafted drafted(UUID clinicId, Invoice invoice) {
        return new InvoiceDrafted(invoice.getId(), clinicId, invoice.getNumber(), invoice.getPatient().getName());
    }
}
