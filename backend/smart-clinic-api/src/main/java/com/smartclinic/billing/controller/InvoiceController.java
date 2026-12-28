package com.smartclinic.billing.controller;

import com.smartclinic.billing.dto.InvoiceItemRequest;
import com.smartclinic.billing.dto.InvoiceListItem;
import com.smartclinic.billing.dto.InvoiceResponse;
import com.smartclinic.billing.dto.InvoiceSummary;
import com.smartclinic.billing.dto.PaymentRequest;
import com.smartclinic.billing.entity.InvoiceStatus;
import com.smartclinic.billing.service.InvoiceService;
import com.smartclinic.common.web.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/invoices")
@PreAuthorize("hasAnyRole('CLINIC_ADMIN', 'RECEPTIONIST')")
public class InvoiceController {

    private final InvoiceService service;

    public InvoiceController(InvoiceService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<InvoiceListItem> list(
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(status, page, size);
    }

    @PreAuthorize("hasRole('CLINIC_ADMIN')")
    @GetMapping("/summary")
    public InvoiceSummary summary(@RequestParam YearMonth month, @RequestParam ZoneId timezone) {
        return service.summary(month, timezone);
    }

    @GetMapping("/{id}")
    public InvoiceResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping("/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse addItem(@PathVariable UUID id, @Valid @RequestBody InvoiceItemRequest request) {
        return service.addItem(id, request);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public InvoiceResponse removeItem(@PathVariable UUID id, @PathVariable UUID itemId) {
        return service.removeItem(id, itemId);
    }

    @PostMapping("/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse pay(@PathVariable UUID id, @Valid @RequestBody PaymentRequest request) {
        return service.pay(id, request);
    }
}
