package com.careq.api.repository;

import com.careq.api.model.SlotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface SlotRepository extends JpaRepository<SlotEntity, UUID> {
    List<SlotEntity> findByStatus(SlotEntity.SlotStatus status);

    List<SlotEntity> findByBookedBy(String bookedBy);

    List<SlotEntity> findByStatusAndDateAndStartTime(SlotEntity.SlotStatus status, LocalDate date, LocalTime startTime);
}
