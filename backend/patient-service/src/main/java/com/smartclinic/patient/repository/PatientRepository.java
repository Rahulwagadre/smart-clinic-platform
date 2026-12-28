package com.smartclinic.patient.repository;

import com.smartclinic.patient.entity.Patient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
import java.util.UUID;

public interface PatientRepository extends JpaRepository<Patient, UUID> {

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant start, Instant end);

    /** {@code pattern} is lower case, with LIKE wildcards already escaped by a backslash. */
    @Query("""
            select p from Patient p
            where lower(p.name) like :pattern escape '\\' or p.phone like :pattern escape '\\'""")
    Page<Patient> search(String pattern, Pageable pageable);
}
