package com.smartclinic.billing.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

/** Empties a demo clinic before it is filled again. */
@Repository
public class DemoCleanup {

    /** Tables that point to others come first. */
    private static final List<String> TABLES =
            List.of("payments", "invoice_items", "invoices", "invoice_counters", "patient_refs");

    private final JdbcClient jdbc;

    public DemoCleanup(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void deleteAllOfClinic(UUID clinicId) {
        for (String table : TABLES) {
            jdbc.sql("DELETE FROM " + table + " WHERE clinic_id = :clinicId").param("clinicId", clinicId).update();
        }
    }
}
