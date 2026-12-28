package com.smartclinic.scheduling.repository;

import com.smartclinic.scheduling.entity.AppointmentSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppointmentSlotRepository extends JpaRepository<AppointmentSlot, UUID> {

    List<AppointmentSlot> findByDoctorIdAndSlotDateOrderByStartTime(UUID doctorId, LocalDate slotDate);

    @Query("select s from AppointmentSlot s join fetch s.doctor where s.id = :id")
    Optional<AppointmentSlot> findWithDoctor(UUID id);

    /**
     * Takes the slot only if it is still open. When two requests race, the database lets one of them
     * change the row, and the other gets 0.
     */
    @Modifying
    @Query("""
            update AppointmentSlot s set s.status = com.smartclinic.scheduling.entity.SlotStatus.BOOKED
            where s.id = :id and s.clinicId = :clinicId
              and s.status = com.smartclinic.scheduling.entity.SlotStatus.OPEN""")
    int take(UUID id, UUID clinicId);

    @Modifying
    @Query("delete from AppointmentSlot s where s.id = :id and s.clinicId = :clinicId")
    void free(UUID id, UUID clinicId);

    @Modifying
    @Query("""
            delete from AppointmentSlot s
            where s.doctor.id = :doctorId and s.clinicId = :clinicId and s.slotDate between :from and :to
              and s.status = com.smartclinic.scheduling.entity.SlotStatus.OPEN""")
    void deleteOpen(UUID doctorId, UUID clinicId, LocalDate from, LocalDate to);

    @Modifying
    @Query("""
            delete from AppointmentSlot s
            where s.clinicId = :clinicId and s.slotDate >= :from
              and s.status = com.smartclinic.scheduling.entity.SlotStatus.OPEN""")
    void deleteOpenOfClinic(UUID clinicId, LocalDate from);
}
