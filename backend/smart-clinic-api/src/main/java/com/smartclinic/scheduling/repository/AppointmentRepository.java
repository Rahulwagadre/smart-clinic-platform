package com.smartclinic.scheduling.repository;

import com.smartclinic.scheduling.entity.Appointment;
import com.smartclinic.scheduling.entity.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    @Query("""
            select a from Appointment a join fetch a.doctor join fetch a.patient
            where a.appointmentDate = :date and (:doctorId is null or a.doctor.id = :doctorId)
            order by a.startTime, a.createdAt""")
    List<Appointment> findDay(LocalDate date, UUID doctorId);

    @Query("select a from Appointment a join fetch a.doctor join fetch a.patient where a.id = :id")
    Optional<Appointment> findDetailed(UUID id);

    long countByDoctorIdAndAppointmentDateBetweenAndStatusIn(
            UUID doctorId, LocalDate from, LocalDate to, Collection<AppointmentStatus> statuses);
}
