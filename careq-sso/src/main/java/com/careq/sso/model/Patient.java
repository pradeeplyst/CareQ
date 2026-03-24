package com.careq.sso.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Data
@Table(name = "patients")
public class Patient {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false)
    private User user;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "medical_record_number", unique = true, length = 50)
    private String medicalRecordNumber;

    @Column(length = 50)
    private String phn; // Personal Health Number

    private LocalDate dob;

    @Column(length = 20)
    private String gender;

    @Column(name = "marital_status", length = 20)
    private String maritalStatus;

    // Referral Information
    @Column(name = "referring_physician", length = 200)
    private String referringPhysician;

    @Column(name = "referral_date")
    private LocalDate referralDate;

    // Delegate Information
    @Column(name = "delegate_first_name", length = 100)
    private String delegateFirstName;

    @Column(name = "delegate_last_name", length = 100)
    private String delegateLastName;

    @Column(name = "delegate_email", length = 255)
    private String delegateEmail;

    @Column(name = "delegate_phone", length = 20)
    private String delegatePhone;

    @Column(name = "delegate_relationship", length = 100)
    private String delegateRelationship;

    @Column(name = "delegate_access_level", length = 50)
    private String delegateAccessLevel;

    // Support Requests
    @Column(name = "interpreter_requested")
    private boolean interpreterRequested = false;

    @Column(name = "delegate_support_requested")
    private boolean delegateSupportRequested = false;

    // Medical Profile (Independent Relation)
    @OneToOne(mappedBy = "patient", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private PatientMedicalProfile medicalProfile;

    @OneToMany(mappedBy = "patient", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PatientCondition> conditions = new ArrayList<>();

    @OneToMany(mappedBy = "patient", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PatientSurgery> surgeries = new ArrayList<>();

    private boolean deceased = false;

    @Column(name = "deceased_date")
    private LocalDateTime deceasedDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
