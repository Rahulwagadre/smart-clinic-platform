package com.smartclinic.billing.service;

import com.smartclinic.billing.dto.InvoiceItemRequest;
import com.smartclinic.billing.dto.InvoiceListItem;
import com.smartclinic.billing.dto.InvoiceResponse;
import com.smartclinic.billing.dto.InvoiceSummary;
import com.smartclinic.billing.dto.PaymentRequest;
import com.smartclinic.billing.entity.Invoice;
import com.smartclinic.billing.entity.InvoiceStatus;
import com.smartclinic.billing.event.InvoicePaid;
import com.smartclinic.billing.repository.InvoiceRepository;
import com.smartclinic.common.MonthRange;
import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.messaging.Outbox;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.common.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;

@Service
public class InvoiceService {

    private final InvoiceRepository repository;
    private final Outbox outbox;

    public InvoiceService(InvoiceRepository repository, Outbox outbox) {
        this.repository = repository;
        this.outbox = outbox;
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceListItem> list(InvoiceStatus status, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by("number").descending());
        return PageResponse.from(repository.findPage(status, pageRequest), InvoiceListItem::from);
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(UUID id) {
        return InvoiceResponse.from(find(id));
    }

    @Transactional
    public InvoiceResponse addItem(UUID id, InvoiceItemRequest request) {
        Invoice invoice = find(id);
        invoice.addItem(request.description().trim(), request.amount());
        return InvoiceResponse.from(invoice);
    }

    @Transactional
    public InvoiceResponse removeItem(UUID id, UUID itemId) {
        Invoice invoice = find(id);
        invoice.removeItem(itemId);
        return InvoiceResponse.from(invoice);
    }

    @Transactional
    public InvoiceResponse pay(UUID id, PaymentRequest request) {
        Invoice invoice = find(id);
        invoice.pay(request.method(), request.amount(), CurrentUser.get().userId(), Instant.now());
        repository.saveAndFlush(invoice);
        outbox.save(Topics.BILLING, id, invoice.getClinicId(), new InvoicePaid(id, invoice.getClinicId(),
                invoice.getNumber(), invoice.getPatient().getName(), invoice.getTotal()));
        return InvoiceResponse.from(invoice);
    }

    /** Money received in the month, whenever the visit was. */
    @Transactional(readOnly = true)
    public InvoiceSummary summary(YearMonth month, ZoneId zone) {
        MonthRange range = MonthRange.of(month, zone);
        return new InvoiceSummary(repository.sumPayments(range.start(), range.end()));
    }

    private Invoice find(UUID id) {
        return repository.findDetailed(id).orElseThrow(() -> ApiException.notFound("Invoice not found"));
    }
}
