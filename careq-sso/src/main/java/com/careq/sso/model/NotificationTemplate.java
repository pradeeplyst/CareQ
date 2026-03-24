package com.careq.sso.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "notification_template", indexes = {
        @Index(name = "idx_notification_template_type", columnList = "notification_type_id"),
        @Index(name = "idx_notification_template_active", columnList = "is_active")
})
public class NotificationTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "notification_type_id", nullable = false)
    private UUID notificationTypeId;

    // Template Details
    @Column(name = "template_name", nullable = false, length = 100)
    private String templateName;

    @Column(length = 255) // For emails
    private String subject;

    @Column(name = "body_template", nullable = false, columnDefinition = "TEXT")
    private String bodyTemplate; // Template with placeholders like {{name}}, ${ORG_NAME}, etc.

    // Template Variables (JSON array of variable names)
    @Column(columnDefinition = "JSONB")
    private String variables; // e.g., ["name", "firstName", "resetLink"]

    // Version Control
    @Column(nullable = false)
    private Integer version = 1;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    // Timestamps
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
