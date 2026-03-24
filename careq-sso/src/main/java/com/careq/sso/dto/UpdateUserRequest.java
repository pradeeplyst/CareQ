package com.careq.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUserRequest {
    // Core Info
    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;
    private Boolean isActive;
    private String status;
    private Boolean setupCompleted;

    // Common Profile & Preferences
    private String address;
    private String city;
    private String province;
    private String postalCode;
    private String fontSize;
    private String languagePreference;
    private String deleteReason;

    // Notifications
    private Boolean emailNotifications;
    private Boolean smsNotifications;
    private Boolean appointmentReminders;
    private Boolean resultAlerts;
    private Boolean otpEmailEnabled;
    private Boolean otpSmsEnabled;

    // Patient Identity
    private String medicalRecordNumber;
    private String phn;
    private String dob;
    private String gender;
    private String maritalStatus;
    private String referringPhysician;
    private String referralDate;
    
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
    
    // Delegate Information
    private String delegateFirstName;
    private String delegateLastName;
    private String delegateEmail;
    private String delegatePhone;
    private String delegateRelationship;
    private String delegateAccessLevel;
    
    // Support Requests
    private Boolean interpreterRequested;
    private Boolean delegateSupportRequested;

    // Practitioner Specific
    private String licenseNumber;
    private String qualification;
    private String specialty;
    private String practitionerPhn;
}
