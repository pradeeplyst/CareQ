package com.careq.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "t_slots", schema = "app")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "doctor_id")
    private String doctorId;

    @Column(name = "nurse_id")
    private String nurseId;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SlotStatus status;

    @Column(name = "locked_by")
    private String lockedBy;

    @Column(name = "lock_expiry_time")
    private LocalDateTime lockExpiryTime;

    @Column(name = "booked_by")
    private String bookedBy;

    @Column(name = "nurse_status")
    private String nurseStatus;

    @Column(name = "patient_status")
    private String patientStatus;

    public enum SlotStatus {
        ADMIN_CREATED,
        DOCTOR_ACCEPTED,
        NURSE_ACCEPTED,
        BOOKED
    }
}
