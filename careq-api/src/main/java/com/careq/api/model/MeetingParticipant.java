package com.careq.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "t_meeting_participants")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MeetingParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "meeting_uuid", nullable = false)
    private String meetingUuid;

    @Column(name = "careq_user_id")
    private UUID careqUserId;

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "user_role")
    private String userRole;

    @Column(name = "user_email")
    private String userEmail;

    @Column(name = "join_time")
    private String joinTime;

    @Column(name = "leave_time")
    private String leaveTime;

    private String duration; // HH:mm:ss

    @Column(name = "registrant_id")
    private String registrantId;

    @Column(name = "created_at")
    private String createdAt;
}
