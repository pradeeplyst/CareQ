package com.careq.sso.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.careq.sso.model.User;
import com.careq.sso.model.Patient;
import com.careq.sso.model.PatientCondition;
import com.careq.sso.model.PatientMedicalProfile;
import com.careq.sso.model.PatientSurgery;
import com.careq.sso.model.Practitioner;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserResponse {

    private UUID id;
    private UUID organizationId;
    private String organizationName;
    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;
    private String role;
    private String status;
    private boolean emailVerified;
    private boolean setupCompleted;
    private boolean requirePasswordUpdate;

    // Common Profile & Preferences
    private String address;
    private String city;
    private String province;
    private String postalCode;
    private String fontSize;
    private String languagePreference;
    private String deleteReason;

    // Notifications
    private boolean emailNotifications;
    private boolean smsNotifications;
    private boolean appointmentReminders;
    private boolean resultAlerts;
    private boolean otpEmailEnabled;
    private boolean otpSmsEnabled;

    @JsonProperty("isActive")
    private boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Role-specific fields (Patient Identity)
    private String medicalRecordNumber;
    private String phn;
    private String dob;
    private String gender;
    private String maritalStatus;
    
    // Patient Medical Profile
    private String emergencyContactName;
    private String emergencyContactPhone;
    private String emergencyContactRelation;
    private String height;
    private String weight;
    private String bloodType;
    private String smokingStatus;
    private String alcoholUse;
    private String exerciseFrequency;
    private String currentMedications;
    private String allergies;
    private String familyHistory;
    private String additionalNotes;
    private List<String> selectedConditions;
    private String conditionsOther;
    private List<String> selectedSurgeries;
    private String surgeriesOther;

    // Delegate Info
    private String delegateFirstName;
    private String delegateLastName;
    private String delegateEmail;
    private String delegatePhone;
    private String delegateRelationship;
    private String delegateAccessLevel;
    private boolean interpreterRequested;
    private boolean delegateSupportRequested;
    
    // Referral Information
    private String referringPhysician;
    private String referralDate;

    // Role-specific fields (Practitioner)
    private String licenseNumber;
    private String qualification;
    private String specialty;

    public static UserResponse fromEntity(User user) {
        return fromEntity(user, null, null, null, null);
    }

    public static UserResponse fromEntity(User user, String organizationName, UUID organizationId) {
        return fromEntity(user, organizationName, organizationId, null, null);
    }

    public static UserResponse fromEntity(User user, String organizationName, UUID organizationId, Patient patient, Practitioner practitioner) {
        UserResponse.UserResponseBuilder builder = UserResponse.builder()
                .id(user.getId())
                .organizationId(organizationId)
                .organizationName(organizationName)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .role(user.getRole())
                .status(user.getStatus())
                .emailVerified(user.isEmailVerified())
                .setupCompleted(user.isSetupCompleted())
                .isActive(user.isActive())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt());

        if (user.getInfo() != null) {
            builder.address(user.getInfo().getAddress())
                   .city(user.getInfo().getCity())
                   .province(user.getInfo().getProvince())
                   .postalCode(user.getInfo().getPostalCode());
        }

        if (user.getConfiguration() != null) {
            builder.fontSize(user.getConfiguration().getFontSize())
                    .languagePreference(user.getConfiguration().getLanguagePreference())
                    .interpreterRequested(user.getConfiguration().isInterpreterRequested())
                    .delegateSupportRequested(user.getConfiguration().isDelegateSupportRequested())
                    .emailNotifications(user.getConfiguration().isEmailNotifications())
                    .smsNotifications(user.getConfiguration().isSmsNotifications())
                    .appointmentReminders(user.getConfiguration().isAppointmentReminders())
                    .resultAlerts(user.getConfiguration().isResultAlerts())
                    .otpEmailEnabled(user.getConfiguration().isOtpEmailEnabled())
                    .otpSmsEnabled(user.getConfiguration().isOtpSmsEnabled())
                    .deleteReason(user.getConfiguration().getDeleteReason());
        }

        if (patient != null) {
            builder.medicalRecordNumber(patient.getMedicalRecordNumber())
                   .phn(patient.getPhn())
                   .dob(patient.getDob() != null ? patient.getDob().toString() : null)
                   .gender(patient.getGender())
                   .maritalStatus(patient.getMaritalStatus())
                   .referringPhysician(patient.getReferringPhysician())
                   .referralDate(patient.getReferralDate() != null ? patient.getReferralDate().toString() : null)
                   .delegateFirstName(patient.getDelegateFirstName())
                   .delegateLastName(patient.getDelegateLastName())
                   .delegateEmail(patient.getDelegateEmail())
                   .delegatePhone(patient.getDelegatePhone())
                   .delegateRelationship(patient.getDelegateRelationship())
                   .delegateAccessLevel(patient.getDelegateAccessLevel())
                   .interpreterRequested(patient.isInterpreterRequested())
                   .delegateSupportRequested(patient.isDelegateSupportRequested());

            // Medical Profile
            PatientMedicalProfile medProfile = patient.getMedicalProfile();
            if (medProfile != null) {
                builder.emergencyContactName(medProfile.getEmergencyContactName())
                       .emergencyContactPhone(medProfile.getEmergencyContactPhone())
                       .emergencyContactRelation(medProfile.getEmergencyContactRelation())
                       .height(medProfile.getHeight())
                       .weight(medProfile.getWeight())
                       .bloodType(medProfile.getBloodType())
                       .smokingStatus(medProfile.getSmokingStatus())
                       .alcoholUse(medProfile.getAlcoholUse())
                       .exerciseFrequency(medProfile.getExerciseFrequency())
                       .currentMedications(medProfile.getCurrentMedications())
                       .allergies(medProfile.getAllergies())
                       .familyHistory(medProfile.getFamilyHistory())
                       .additionalNotes(medProfile.getAdditionalNotes())
                       .conditionsOther(medProfile.getConditionsOther())
                       .surgeriesOther(medProfile.getSurgeriesOther());
            }

            if (patient.getConditions() != null) {
                builder.selectedConditions(patient.getConditions().stream()
                        .map(PatientCondition::getConditionName)
                        .collect(Collectors.toList()));
            }

            if (patient.getSurgeries() != null) {
                builder.selectedSurgeries(patient.getSurgeries().stream()
                        .map(PatientSurgery::getSurgeryName)
                        .collect(Collectors.toList()));
            }
        }

        if (practitioner != null) {
            builder.licenseNumber(practitioner.getLicenseNumber())
                   .qualification(practitioner.getQualification())
                   .specialty(practitioner.getSpecialty());
            if (practitioner.getPhn() != null) {
                builder.phn(practitioner.getPhn());
            }
        }

        return builder.build();
    }
}
