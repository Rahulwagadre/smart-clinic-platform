package com.smartclinic.billing.repository;

import com.smartclinic.billing.entity.Invoice;
import com.smartclinic.billing.entity.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    @Query(value = "select i from Invoice i join fetch i.patient where :status is null or i.status = :status",
            countQuery = "select count(i) from Invoice i where :status is null or i.status = :status")
    Page<Invoice> findPage(InvoiceStatus status, Pageable pageable);

    @Query("select i from Invoice i join fetch i.patient left join fetch i.items left join fetch i.payment where i.id = :id")
    Optional<Invoice> findDetailed(UUID id);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.receivedAt >= :start and p.receivedAt < :end")
    BigDecimal sumPayments(Instant start, Instant end);
}
