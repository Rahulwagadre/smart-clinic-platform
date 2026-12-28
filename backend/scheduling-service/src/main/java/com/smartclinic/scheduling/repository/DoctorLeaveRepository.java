package com.smartclinic.scheduling.repository;

import com.smartclinic.scheduling.entity.DoctorLeave;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorLeaveRepository extends JpaRepository<DoctorLeave, UUID> {

    List<DoctorLeave> findByDoctorIdAndToDateGreaterThanEqualOrderByFromDate(UUID doctorId, LocalDate from);

    Optional<DoctorLeave> findByIdAndDoctorId(UUID id, UUID doctorId);

    @Query("select count(l) > 0 from DoctorLeave l where l.doctor.id = :doctorId and l.fromDate <= :to and l.toDate >= :from")
    boolean overlaps(UUID doctorId, LocalDate from, LocalDate to);
}
