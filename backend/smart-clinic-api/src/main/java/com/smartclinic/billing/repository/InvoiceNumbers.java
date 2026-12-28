package com.smartclinic.billing.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.util.UUID;

@Repository
public class InvoiceNumbers {

    private final JdbcClient jdbc;

    public InvoiceNumbers(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Safe when two visits end together: the second waits for the first, and a rollback leaves no gap. */
    public long next(UUID clinicId) {
        return jdbc.sql("""
                        INSERT INTO billing.invoice_counters (clinic_id, last_number) VALUES (:clinicId, 1)
                        ON CONFLICT (clinic_id) DO UPDATE SET last_number = invoice_counters.last_number + 1
                        RETURNING last_number""")
                .param("clinicId", clinicId)
                .query(Long.class)
                .single();
    }
}
