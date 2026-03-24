package com.careq.sso.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "system_config", indexes = {
        @Index(name = "idx_system_config_org", columnList = "organization_id"),
        @Index(name = "idx_system_config_key", columnList = "config_key"),
        @Index(name = "idx_system_config_category", columnList = "category")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_org_config_key", columnNames = { "organization_id", "config_key" })
})
public class SystemConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    // Configuration Key-Value
    @Column(name = "config_key", nullable = false, length = 100)
    private String configKey; // e.g., ORG_NAME, DOMAIN_LINK, SUPPORT_EMAIL

    @Column(name = "config_value", nullable = false, columnDefinition = "TEXT")
    private String configValue;

    @Column(columnDefinition = "TEXT")
    private String description;

    // Category for grouping
    @Column(length = 50)
    private String category = "GENERAL"; // GENERAL, EMAIL, BRANDING, etc.

    // Data Type (for validation)
    @Column(name = "data_type", length = 20)
    private String dataType = "STRING"; // STRING, URL, EMAIL, NUMBER, BOOLEAN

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
