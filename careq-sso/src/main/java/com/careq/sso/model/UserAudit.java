package com.careq.sso.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "user_audit", indexes = {
        @Index(name = "idx_user_audit_user_id", columnList = "user_id"),
        @Index(name = "idx_user_audit_email", columnList = "email"),
        @Index(name = "idx_user_audit_phone", columnList = "phone_number"),
        @Index(name = "idx_user_audit_action", columnList = "action"),
        @Index(name = "idx_user_audit_ip", columnList = "ip_address"),
        @Index(name = "idx_user_audit_status", columnList = "status"),
        @Index(name = "idx_user_audit_attempted_at", columnList = "attempted_at")
})
public class UserAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // User Information
    @Column(name = "user_id") // Nullable for failed attempts
    private UUID userId;

    @Column(length = 255)
    private String email;

    @Column(name = "phone_number", length = 20) // For phone-only users
    private String phoneNumber;

    // Action Details
    @Column(nullable = false, length = 50)
    private String action; // USER_CREATED, LOGIN, LOGOUT, PASSWORD_SET, PASSWORD_RESET, etc.

    @Column(length = 50)
    private String role; // Role attempted/assigned

    // Request Information
    @Column(name = "ip_address", nullable = false, length = 45) // Supports IPv6
    private String ipAddress;

    @Column(name = "user_agent", columnDefinition = "TEXT")
    private String userAgent;

    // Result
    @Column(nullable = false, length = 50)
    private String status; // SUCCESS, FAILED, REJECTED, INVALID_CREDENTIALS, etc.

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    // Timestamps
    @CreationTimestamp
    @Column(name = "attempted_at", nullable = false, updatable = false)
    private LocalDateTime attemptedAt;
}
