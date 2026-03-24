package com.careq.sso.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Data
@Table(name = "\"user\"")
public class User {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(unique = true, length = 255)
    private String email;

    @Column(name = "phone_number", nullable = false, length = 20)
    private String phoneNumber;

    @Column(nullable = false, length = 50)
    private String role;

    @Column(length = 50)
    private String status;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private UserConfiguration configuration;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private UserInfo info;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = false;

    @Column(name = "admin_approved", nullable = false)
    private boolean adminApproved = true;

    @Column(name = "setup_completed", nullable = false)
    private boolean setupCompleted = false;

    @Column(name = "require_password_update", nullable = false)
    private boolean requirePasswordUpdate = false;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    // Helper to ensure bidirectional link
    public void setConfiguration(UserConfiguration config) {
        if (config == null) {
            if (this.configuration != null) {
                this.configuration.setUser(null);
            }
        } else {
            config.setUser(this);
        }
        this.configuration = config;
    }

    public void setInfo(UserInfo info) {
        if (info == null) {
            if (this.info != null) {
                this.info.setUser(null);
            }
        } else {
            info.setUser(this);
        }
        this.info = info;
    }

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
