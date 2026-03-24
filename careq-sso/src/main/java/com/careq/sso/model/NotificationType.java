package com.careq.sso.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "notification_type", indexes = {
        @Index(name = "idx_notification_type_code", columnList = "type_code"),
        @Index(name = "idx_notification_type_category", columnList = "category")
})
public class NotificationType {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Type Details
    @Column(name = "type_code", unique = true, nullable = false, length = 50)
    private String typeCode; // SET_PASSWORD, EMAIL_VERIFICATION, PASSWORD_RESET, etc.

    @Column(name = "type_name", nullable = false, length = 100)
    private String typeName;

    @Column(columnDefinition = "TEXT")
    private String description;

    // Category
    @Column(nullable = false, length = 50)
    private String category; // EMAIL, SMS, PUSH

    // Status
    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
