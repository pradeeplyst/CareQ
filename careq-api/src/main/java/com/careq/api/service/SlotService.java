package com.careq.api.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.careq.api.dto.Slot;
import com.careq.api.dto.Slot.SlotStatus;
import com.careq.api.model.SlotEntity;
import com.careq.api.repository.SlotRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class SlotService {

    private final SlotRepository slotRepository;
    private final RoundRobinService roundRobinService;

    // Lock duration in minutes
    private static final long LOCK_DURATION_MINUTES = 5;

    @Transactional
    public Slot createSlot(Slot slotDto) {
        SlotEntity entity = SlotEntity.builder()
                .date(slotDto.getDate())
                .startTime(slotDto.getStartTime())
                .endTime(slotDto.getEndTime())
                .status(SlotEntity.SlotStatus.ADMIN_CREATED)
                .build();

        entity = slotRepository.save(entity);
        log.info("Created slot as Admin: {}", entity);
        return mapToDto(entity);
    }

    @Transactional
    public List<Slot> createSlots(List<Slot> newSlots) {
        return newSlots.stream()
                .map(this::createSlot)
                .collect(Collectors.toList());
    }

    public List<Slot> getAllSlots() {
        return slotRepository.findAll().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    public List<Slot> getAvailableSlots() {
        return slotRepository.findByStatus(SlotEntity.SlotStatus.NURSE_ACCEPTED).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    public List<Slot> getPatientSlots(String patientId) {
        return slotRepository.findByBookedBy(patientId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public void deleteSlot(String slotId) {
        slotRepository.deleteById(UUID.fromString(slotId));
        log.info("Deleted slot: {}", slotId);
    }

    @Transactional
    public Slot confirmDoctorAvailability(String slotId, String doctorId) {
        SlotEntity sourceEntity = slotRepository.findById(UUID.fromString(slotId))
                .orElseThrow(() -> new RuntimeException("Slot not found"));

        if (sourceEntity.getStatus() != SlotEntity.SlotStatus.ADMIN_CREATED) {
            throw new RuntimeException("Slot is not in ADMIN_CREATED status");
        }

        // Instead of updating the ADMIN_CREATED slot, create a new DOCTOR_ACCEPTED
        // slot.
        // This keeps the ADMIN_CREATED slot available for other doctors.
        SlotEntity newEntity = SlotEntity.builder()
                .date(sourceEntity.getDate())
                .startTime(sourceEntity.getStartTime())
                .endTime(sourceEntity.getEndTime())
                .doctorId(doctorId)
                .status(SlotEntity.SlotStatus.DOCTOR_ACCEPTED)
                .build();

        newEntity = slotRepository.save(newEntity);
        log.info("Doctor {} accepted slot {} (Created new instance: {})", doctorId, slotId, newEntity.getId());
        return mapToDto(newEntity);
    }

    @Transactional
    public Slot confirmNurseAvailability(LocalDate date, LocalTime startTime, String nurseId) {
        // Sanity check: Ensure this nurse hasn't already accepted a slot at this time
        List<SlotEntity> myExistingSlots = slotRepository.findByStatusAndDateAndStartTime(
                SlotEntity.SlotStatus.NURSE_ACCEPTED, date, startTime);

        boolean alreadyAccepted = myExistingSlots.stream()
                .anyMatch(s -> nurseId.equals(s.getNurseId()));

        if (alreadyAccepted) {
            throw new RuntimeException("You have already accepted a slot for this time.");
        }

        List<SlotEntity> availableDoctorSlots = slotRepository.findByStatusAndDateAndStartTime(
                SlotEntity.SlotStatus.DOCTOR_ACCEPTED, date, startTime);

        if (availableDoctorSlots.isEmpty()) {
            throw new RuntimeException("No doctors available for this time slot");
        }

        // Pick the first available doctor slot (Sequential assignment)
        SlotEntity entity = availableDoctorSlots.get(0);

        entity.setNurseId(nurseId);
        entity.setNurseStatus("ACCEPTED");
        entity.setStatus(SlotEntity.SlotStatus.NURSE_ACCEPTED);

        entity = slotRepository.save(entity);
        log.info("Nurse {} accepted slot for {} at {} (Doctor: {})", nurseId, date, startTime, entity.getDoctorId());
        return mapToDto(entity);
    }

    @Transactional
    public synchronized Slot lockSlotByTime(LocalDate date, LocalTime startTime, String patientId) {
        List<SlotEntity> availableSlots = slotRepository.findByStatusAndDateAndStartTime(
                SlotEntity.SlotStatus.NURSE_ACCEPTED, date, startTime);

        // Filter out slots locked by others (or already booked)
        List<SlotEntity> unlockableSlots = availableSlots.stream()
                .filter(s -> s.getLockedBy() == null || patientId.equals(s.getLockedBy()))
                .collect(Collectors.toList());

        if (unlockableSlots.isEmpty()) {
            throw new RuntimeException("No available nurse slots for this time. They may be locked by other patients.");
        }

        // Sequential assignment (as requested for "round robin" flow in earlier parts)
        SlotEntity entity = unlockableSlots.get(0);

        entity.setLockedBy(patientId);
        entity.setLockExpiryTime(LocalDateTime.now().plusMinutes(LOCK_DURATION_MINUTES));

        entity = slotRepository.save(entity);
        log.info("Slot {} (Nurse: {}) locked by Patient {} until {} for {} at {}",
                entity.getId(), entity.getNurseId(), patientId, entity.getLockExpiryTime(), date, startTime);
        return mapToDto(entity);
    }

    @Transactional
    public synchronized Slot lockSlot(String slotId, String patientId) {
        SlotEntity entity = slotRepository.findById(UUID.fromString(slotId))
                .orElseThrow(() -> new RuntimeException("Slot not found"));

        if (entity.getStatus() != SlotEntity.SlotStatus.NURSE_ACCEPTED) {
            throw new RuntimeException("Slot is not available for patient booking");
        }

        entity.setLockedBy(patientId);
        entity.setLockExpiryTime(LocalDateTime.now().plusMinutes(LOCK_DURATION_MINUTES));

        entity = slotRepository.save(entity);
        log.info("Slot {} locked by {} until {}", slotId, patientId, entity.getLockExpiryTime());
        return mapToDto(entity);
    }

    @Transactional
    public synchronized Slot confirmBooking(String slotId, String patientId) {
        SlotEntity entity = slotRepository.findById(UUID.fromString(slotId))
                .orElseThrow(() -> new RuntimeException("Slot not found"));

        if (entity.getStatus() == SlotEntity.SlotStatus.BOOKED) {
            throw new RuntimeException("Slot is already booked");
        }

        if (entity.getLockedBy() != null && !patientId.equals(entity.getLockedBy())) {
            throw new RuntimeException("Slot is locked by another user");
        }

        entity.setStatus(SlotEntity.SlotStatus.BOOKED);
        entity.setBookedBy(patientId);
        entity.setPatientStatus("BOOKED");
        entity.setLockedBy(null);
        entity.setLockExpiryTime(null);

        entity = slotRepository.save(entity);
        log.info("Slot {} booked by {}", slotId, patientId);
        return mapToDto(entity);
    }

    @Transactional
    public synchronized Slot releaseSlot(String slotId, String patientId) {
        SlotEntity entity = slotRepository.findById(UUID.fromString(slotId))
                .orElseThrow(() -> new RuntimeException("Slot not found"));

        if (patientId.equals(entity.getLockedBy())) {
            entity.setLockedBy(null);
            entity.setLockExpiryTime(null);
            entity = slotRepository.save(entity);
            log.info("Slot {} released by {}", slotId, patientId);
        }
        return mapToDto(entity);
    }

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void cleanupExpiredLocks() {
        LocalDateTime now = LocalDateTime.now();
        List<SlotEntity> lockedSlots = slotRepository.findAll().stream()
                .filter(s -> s.getLockedBy() != null && s.getLockExpiryTime() != null
                        && s.getLockExpiryTime().isBefore(now))
                .collect(Collectors.toList());

        for (SlotEntity entity : lockedSlots) {
            entity.setLockedBy(null);
            entity.setLockExpiryTime(null);
            slotRepository.save(entity);
        }

        if (!lockedSlots.isEmpty()) {
            log.info("Cleaned up {} expired slot locks", lockedSlots.size());
        }
    }

    private Slot mapToDto(SlotEntity entity) {
        return Slot.builder()
                .id(entity.getId().toString())
                .doctorId(entity.getDoctorId())
                .nurseId(entity.getNurseId())
                .date(entity.getDate())
                .startTime(entity.getStartTime())
                .endTime(entity.getEndTime())
                .status(mapStatus(entity.getStatus()))
                .lockedBy(entity.getLockedBy())
                .lockExpiryTime(entity.getLockExpiryTime())
                .bookedBy(entity.getBookedBy())
                .nurseStatus(entity.getNurseStatus())
                .patientStatus(entity.getPatientStatus())
                .build();
    }

    private SlotStatus mapStatus(SlotEntity.SlotStatus status) {
        switch (status) {
            case ADMIN_CREATED:
                return SlotStatus.ADMIN_CREATED;
            case DOCTOR_ACCEPTED:
                return SlotStatus.DOCTOR_ACCEPTED;
            case NURSE_ACCEPTED:
                return SlotStatus.NURSE_ACCEPTED;
            case BOOKED:
                return SlotStatus.BOOKED;
            default:
                return SlotStatus.AVAILABLE;
        }
    }
}
