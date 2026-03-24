package com.careq.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "t_meeting_metadata")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MeetingDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "meeting_uuid", unique = true, nullable = false)
    private String meetingUuid;

    @Column(name = "meeting_id")
    private String meetingId;

    @Column(name = "meeting_summary")
    private byte[] meetingSummary;

    private String topic;

    @Column(columnDefinition = "TEXT")
    private String agenda;

    @Column(name = "start_time")
    private String startTime;

    @Column(name = "actual_start_time")
    private String actualStartTime;

    @Column(name = "actual_end_time")
    private String actualEndTime;

    @Column(name = "scheduled_time_range")
    private String scheduledTimeRange;

    @Column(name = "booking_time")
    private String bookingTime;

    private String duration; // HH:mm:ss

    @Column(name = "host_email")
    private String hostEmail;

    @Column(name = "doctor_email")
    private String doctorEmail;

    @Column(name = "nurse_email")
    private String nurseEmail;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "join_url", columnDefinition = "TEXT")
    private String joinUrl;

    private String status; // STARTED, ENDED, WAITING

    @Column(name = "transcript_sent")
    private boolean transcriptSent = false;

    @Column(name = "transcript_check_exhausted")
    private boolean transcriptCheckExhausted = false;

    @Column(name = "is_notified")
    private boolean isNotified = false;

    @Column(name = "chart_review_status")
    private String chartReviewStatus = "PENDING";

    @Column(name = "created_at")
    private String createdAt;

    @Column(name = "updated_at")
    private String updatedAt;
}
