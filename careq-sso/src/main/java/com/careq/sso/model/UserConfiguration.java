package com.careq.sso.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "user_configuration")
public class UserConfiguration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false)
    private User user;

    // UI & Language Preferences
    @Column(name = "font_size", length = 20)
    private String fontSize = "medium";

    @Column(name = "language_preference", length = 50)
    private String languagePreference = "English";

    @Column(name = "interpreter_requested")
    private boolean interpreterRequested = false;

    @Column(name = "delegate_support_requested")
    private boolean delegateSupportRequested = false;

    // Notification Preferences
    @Column(name = "email_notifications")
    private boolean emailNotifications = true;

    @Column(name = "sms_notifications")
    private boolean smsNotifications = false;

    @Column(name = "appointment_reminders")
    private boolean appointmentReminders = true;

    @Column(name = "result_alerts")
    private boolean resultAlerts = true;

    // Security Preferences
    @Column(name = "otp_email_enabled")
    private boolean otpEmailEnabled = true;

    @Column(name = "otp_sms_enabled")
    private boolean otpSmsEnabled = true;

    @Column(name = "delete_reason", columnDefinition = "TEXT")
    private String deleteReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
