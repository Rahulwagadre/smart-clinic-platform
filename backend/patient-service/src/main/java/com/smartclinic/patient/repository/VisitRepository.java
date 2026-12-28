package com.smartclinic.patient.repository;

import com.smartclinic.patient.entity.Visit;
import com.smartclinic.patient.entity.VisitStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VisitRepository extends JpaRepository<Visit, UUID> {

    @Query("""
            select v from Visit v join fetch v.patient
            where v.doctorUserId = :doctorUserId and v.status = com.smartclinic.patient.entity.VisitStatus.OPEN
            order by v.visitDate, v.startTime""")
    List<Visit> findQueue(UUID doctorUserId);

    boolean existsByAppointmentId(UUID appointmentId);

    @Query("select v from Visit v join fetch v.patient left join fetch v.prescription where v.id = :id")
    Optional<Visit> findDetailed(UUID id);

    @Query("""
            select v from Visit v left join fetch v.prescription
            where v.patient.id = :patientId and v.status = com.smartclinic.patient.entity.VisitStatus.COMPLETED
            order by v.visitDate desc, v.startTime desc""")
    List<Visit> findHistory(UUID patientId);
}
