package com.careq.api.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Slot {
    private String id;
    private String doctorId;
    private String nurseId;
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;
    private SlotStatus status;
    private String lockedBy;
    private LocalDateTime lockExpiryTime;
    private String bookedBy;
    private String nurseStatus;
    private String patientStatus;

    public enum SlotStatus {
        ADMIN_CREATED,
        DOCTOR_ACCEPTED,
        NURSE_ACCEPTED,
        BOOKED,
        LOCKED,
        AVAILABLE // Keep for backward compatibility if needed, though we will use granular ones
    }
}
