package com.careq.sso.service;

import com.careq.sso.dto.CreateUserRequest;
import com.careq.sso.dto.UpdateUserRequest;
import com.careq.sso.dto.UserResponse;
import com.careq.sso.model.*;
import com.careq.sso.repository.OrganizationRepository;
import com.careq.sso.repository.PatientRepository;
import com.careq.sso.repository.PractitionerRepository;
import com.careq.sso.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service for managing users with proper transaction handling and rollback
 * mechanisms.
 * Ensures Business DB and Keycloak remain synchronized.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserManagementService {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final PatientRepository patientRepository;
    private final PractitionerRepository practitionerRepository;
    private final KeycloakAdminService keycloakAdminService;
    private final NotificationServiceImpl notificationService;

    /**
     * Create user with proper transaction handling.
     */
    @Transactional
    public UserResponse createUser(CreateUserRequest request, UUID organizationId, String organizationName) {
        log.info("Creating user: {} for organization: {}", request.getEmail(), organizationId);

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("User already exists with email: " + request.getEmail());
        }

        if (userRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new RuntimeException("User already exists with phone number: " + request.getPhoneNumber());
        }

        KeycloakAdminService.UserCreationResult creationResult;
        try {
            creationResult = keycloakAdminService.createUser(
                    request.getEmail(),
                    request.getFirstName(),
                    request.getLastName(),
                    request.getPhoneNumber(),
                    request.getRole(),
                    request.getIsActive());
            log.info("User created in Keycloak with ID: {}", creationResult.userId());
        } catch (Exception e) {
            log.error("Failed to create user in Keycloak: {}", e.getMessage(), e);
            if (e.getMessage() != null && e.getMessage().contains("already exists")) {
                throw new IllegalArgumentException("A user with this email address already exists in the system.");
            }
            throw new RuntimeException("Failed to register user securely. Please try again.");
        }

        try {
            User user = new User();
            user.setId(UUID.fromString(creationResult.userId()));
            user.setEmail(request.getEmail());
            user.setFirstName(request.getFirstName());
            user.setLastName(request.getLastName());
            user.setPhoneNumber(request.getPhoneNumber());
            user.setRole(request.getRole());
            user.setActive(request.getIsActive() != null ? request.getIsActive() : true);
            user.setEmailVerified(false);
            user.setRequirePasswordUpdate(true); // Flag set in Business DB for new users

            // Initialize with default configuration and info
            user.setConfiguration(new UserConfiguration());
            user.setInfo(new UserInfo());

            user = userRepository.saveAndFlush(user);
            log.info("User saved to Business DB with ID: {}", user.getId());

            Patient patient = null;
            Practitioner practitioner = null;

            if ("PATIENT".equalsIgnoreCase(request.getRole())) {
                patient = createPatientProfile(user, request, organizationId);
                patient = patientRepository.saveAndFlush(patient);
                log.info("Patient profile created for user: {}", user.getId());
            } else if ("DOCTOR".equalsIgnoreCase(request.getRole()) || "CLINICAL_STAFF".equalsIgnoreCase(request.getRole())) {
                practitioner = createPractitionerProfile(user, request, organizationId);
                practitioner = practitionerRepository.saveAndFlush(practitioner);
                log.info("Practitioner profile created for user: {}", user.getId());
            }

            // Send Password Reset/Set Email
            keycloakAdminService.sendPasswordResetEmail(organizationId, user.getEmail(), user.getFirstName(), creationResult.temporaryPassword());
            log.info("Temporary password email sent to: {}", user.getEmail());

            return UserResponse.fromEntity(user, organizationName, organizationId, patient, practitioner);
        } catch (Exception e) {
            log.error("CRITICAL: Failed to create user in Business DB. Triggering Keycloak rollback for userId: {}. Error: {}", creationResult != null ? creationResult.userId() : "unknown", e.getMessage());
            if (creationResult != null && creationResult.userId() != null) {
                try {
                    keycloakAdminService.deleteUser(creationResult.userId());
                    log.info("Successfully rolled back Keycloak user: {}", creationResult.userId());
                } catch (Exception rollbackEx) {
                    log.error("FATAL: Failed to rollback Keycloak user: {}. Manual intervention required.", creationResult.userId(), rollbackEx);
                }
            }
            throw new RuntimeException("Failed to save user to Business DB. Transaction rolled back and Keycloak sanitized.", e);
        }
    }


    private Patient createPatientProfile(User user, CreateUserRequest request, UUID organizationId) {
        Patient p = new Patient();
        p.setUser(user);
        p.setOrganizationId(organizationId);
        p.setMedicalRecordNumber(request.getMedicalRecordNumber());
        p.setPhn(request.getPhn());
        if (request.getDob() != null && !request.getDob().isEmpty()) {
            p.setDob(LocalDate.parse(request.getDob()));
        }
        p.setGender(request.getGender());
        p.setMaritalStatus(request.getMaritalStatus());
        p.setReferringPhysician(request.getReferringPhysician());
        if (request.getReferralDate() != null && !request.getReferralDate().isEmpty()) {
            p.setReferralDate(LocalDate.parse(request.getReferralDate()));
        }
        
        // Delegate
        p.setDelegateFirstName(request.getDelegateFirstName());
        p.setDelegateLastName(request.getDelegateLastName());
        p.setDelegateEmail(request.getDelegateEmail());
        p.setDelegatePhone(request.getDelegatePhone());
        p.setDelegateRelationship(request.getDelegateRelationship());
        p.setDelegateAccessLevel(request.getDelegateAccessLevel());
        if (request.getInterpreterRequested() != null) p.setInterpreterRequested(request.getInterpreterRequested());
        if (request.getDelegateSupportRequested() != null) p.setDelegateSupportRequested(request.getDelegateSupportRequested());

        // Medical Profile
        PatientMedicalProfile med = new PatientMedicalProfile();
        med.setPatient(p);
        mapMedicalProfile(med, request);
        p.setMedicalProfile(med);

        // Conditions & Surgeries
        if (request.getSelectedConditions() != null) {
            p.setConditions(request.getSelectedConditions().stream()
                .map(name -> {
                    PatientCondition pc = new PatientCondition();
                    pc.setPatient(p);
                    pc.setConditionName(name);
                    return pc;
                }).collect(Collectors.toList()));
        }

        if (request.getSelectedSurgeries() != null) {
            p.setSurgeries(request.getSelectedSurgeries().stream()
                .map(name -> {
                    PatientSurgery ps = new PatientSurgery();
                    ps.setPatient(p);
                    ps.setSurgeryName(name);
                    return ps;
                }).collect(Collectors.toList()));
        }

        return p;
    }

    private void mapMedicalProfile(PatientMedicalProfile med, CreateUserRequest request) {
        med.setEmergencyContactName(request.getEmergencyContactName());
        med.setEmergencyContactPhone(request.getEmergencyContactPhone());
        med.setEmergencyContactRelation(request.getEmergencyContactRelation());
        med.setHeight(request.getHeight());
        med.setWeight(request.getWeight());
        med.setBloodType(request.getBloodType());
        med.setSmokingStatus(request.getSmokingStatus());
        med.setAlcoholUse(request.getAlcoholUse());
        med.setExerciseFrequency(request.getExerciseFrequency());
        med.setCurrentMedications(request.getCurrentMedications());
        med.setAllergies(request.getAllergies());
        med.setFamilyHistory(request.getFamilyHistory());
        med.setAdditionalNotes(request.getAdditionalNotes());
        med.setConditionsOther(request.getConditionsOther());
        med.setSurgeriesOther(request.getSurgeriesOther());
    }

    private Practitioner createPractitionerProfile(User user, CreateUserRequest request, UUID organizationId) {
        Practitioner pr = new Practitioner();
        pr.setUser(user);
        pr.setOrganizationId(organizationId);
        pr.setLicenseNumber(request.getLicenseNumber());
        pr.setQualification(request.getQualification());
        pr.setSpecialty(request.getSpecialty());
        pr.setPhn(request.getPractitionerPhn());
        return pr;
    }

    /**
     * Update user with proper transaction handling.
     */
    @Transactional
    public UserResponse updateUser(@lombok.NonNull UUID userId, UpdateUserRequest request) {
        log.info("Updating user: {}", userId);

        User user = userRepository.findById(java.util.Objects.requireNonNull(userId))
                .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));

        String originalFirstName = user.getFirstName();
        String originalLastName = user.getLastName();
        String originalEmail = user.getEmail();
        String originalPhoneNumber = user.getPhoneNumber();

        if (request.getFirstName() != null) user.setFirstName(request.getFirstName());
        if (request.getLastName() != null) user.setLastName(request.getLastName());
        if (request.getEmail() != null) user.setEmail(request.getEmail());
        if (request.getPhoneNumber() != null) user.setPhoneNumber(request.getPhoneNumber());

        if (request.getIsActive() != null) {
            // Trigger email if user is being deactivated (first time)
            if (user.isActive() && !request.getIsActive()) {
                try {
                    sendAccountDeletionEmail(user);
                } catch (Exception e) {
                    log.warn("Failed to send account deactivation email to {}: {}", user.getEmail(), e.getMessage());
                }
            }
            user.setActive(request.getIsActive());
        }
        if (request.getStatus() != null) user.setStatus(request.getStatus());
        if (request.getSetupCompleted() != null) user.setSetupCompleted(request.getSetupCompleted());

        // Update Common Fields
        updateCommonProfile(user, request);

        user = userRepository.save(user);
        log.info("User updated in Business DB: {}", userId);

        Patient patient = null;
        Practitioner practitioner = null;

        if ("PATIENT".equalsIgnoreCase(user.getRole())) {
            patient = patientRepository.findByUserId(userId).map(p -> {
                updatePatientProfile(p, request);
                return patientRepository.save(p);
            }).orElse(null);
        } else if ("DOCTOR".equalsIgnoreCase(user.getRole()) || "CLINICAL_STAFF".equalsIgnoreCase(user.getRole())) {
            practitioner = practitionerRepository.findByUserId(userId).map(p -> {
                p.setLicenseNumber(request.getLicenseNumber());
                p.setQualification(request.getQualification());
                p.setSpecialty(request.getSpecialty());
                p.setPhn(request.getPractitionerPhn());
                return practitionerRepository.save(p);
            }).orElse(null);
        }

        try {
            keycloakAdminService.updateUser(user.getId().toString(), user.getFirstName(), user.getLastName(), user.getEmail(), user.getPhoneNumber(), user.isActive());
        } catch (Exception e) {
            log.error("Failed to update user in Keycloak: {}", e.getMessage(), e);
            user.setFirstName(originalFirstName);
            user.setLastName(originalLastName);
            user.setEmail(originalEmail);
            user.setPhoneNumber(originalPhoneNumber);
            userRepository.save(user);
            throw new RuntimeException("Failed to update user in Keycloak. Transaction rolled back.", e);
        }

        UUID currentOrgId = getOrganizationIdForUser(user);
        String orgName = findOrganizationName(currentOrgId);

        return UserResponse.fromEntity(user, orgName, currentOrgId, patient, practitioner);
    }

    private void updateCommonProfile(User user, UpdateUserRequest request) {
        updateUserInfo(user, request);

        UserConfiguration config = user.getConfiguration();
        if (config == null) {
            config = new UserConfiguration();
            user.setConfiguration(config);
        }

        if (request.getFontSize() != null) config.setFontSize(request.getFontSize());
        if (request.getLanguagePreference() != null) config.setLanguagePreference(request.getLanguagePreference());
        if (request.getInterpreterRequested() != null) config.setInterpreterRequested(request.getInterpreterRequested());
        if (request.getDelegateSupportRequested() != null) config.setDelegateSupportRequested(request.getDelegateSupportRequested());

        if (request.getEmailNotifications() != null) config.setEmailNotifications(request.getEmailNotifications());
        if (request.getSmsNotifications() != null) config.setSmsNotifications(request.getSmsNotifications());
        if (request.getAppointmentReminders() != null) config.setAppointmentReminders(request.getAppointmentReminders());
        if (request.getResultAlerts() != null) config.setResultAlerts(request.getResultAlerts());
        if (request.getOtpEmailEnabled() != null) config.setOtpEmailEnabled(request.getOtpEmailEnabled());
        if (request.getOtpSmsEnabled() != null) config.setOtpSmsEnabled(request.getOtpSmsEnabled());
        if (request.getDeleteReason() != null) config.setDeleteReason(request.getDeleteReason());
    }

    private void updateUserInfo(User user, UpdateUserRequest request) {
        UserInfo info = user.getInfo();
        if (info == null) {
            info = new UserInfo();
            user.setInfo(info);
        }

        if (request.getAddress() != null) info.setAddress(request.getAddress());
        if (request.getCity() != null) info.setCity(request.getCity());
        if (request.getProvince() != null) info.setProvince(request.getProvince());
        if (request.getPostalCode() != null) info.setPostalCode(request.getPostalCode());
    }

    private void updatePatientProfile(Patient p, UpdateUserRequest request) {
        p.setMedicalRecordNumber(request.getMedicalRecordNumber());
        p.setPhn(request.getPhn());
        if (request.getDob() != null && !request.getDob().isEmpty()) {
            p.setDob(LocalDate.parse(request.getDob()));
        }
        p.setGender(request.getGender());
        p.setMaritalStatus(request.getMaritalStatus());
        p.setReferringPhysician(request.getReferringPhysician());
        if (request.getReferralDate() != null && !request.getReferralDate().isEmpty()) {
            p.setReferralDate(LocalDate.parse(request.getReferralDate()));
        }
        p.setDelegateFirstName(request.getDelegateFirstName());
        p.setDelegateLastName(request.getDelegateLastName());
        p.setDelegateEmail(request.getDelegateEmail());
        p.setDelegatePhone(request.getDelegatePhone());
        p.setDelegateRelationship(request.getDelegateRelationship());
        p.setDelegateAccessLevel(request.getDelegateAccessLevel());
        if (request.getInterpreterRequested() != null) p.setInterpreterRequested(request.getInterpreterRequested());
        if (request.getDelegateSupportRequested() != null) p.setDelegateSupportRequested(request.getDelegateSupportRequested());

        // Update Medical Profile
        PatientMedicalProfile med = p.getMedicalProfile();
        if (med == null) {
            med = new PatientMedicalProfile();
            med.setPatient(p);
            p.setMedicalProfile(med);
        }
        updateMedicalProfile(med, request);

        // Update Conditions (Replace strategy)
        if (request.getSelectedConditions() != null) {
            p.getConditions().clear();
            p.getConditions().addAll(request.getSelectedConditions().stream()
                .map(name -> {
                    PatientCondition pc = new PatientCondition();
                    pc.setPatient(p);
                    pc.setConditionName(name);
                    return pc;
                }).collect(Collectors.toList()));
        }

        if (request.getSelectedSurgeries() != null) {
            p.getSurgeries().clear();
            p.getSurgeries().addAll(request.getSelectedSurgeries().stream()
                .map(name -> {
                    PatientSurgery ps = new PatientSurgery();
                    ps.setPatient(p);
                    ps.setSurgeryName(name);
                    return ps;
                }).collect(Collectors.toList()));
        }
    }

    private void updateMedicalProfile(PatientMedicalProfile med, UpdateUserRequest request) {
        if (request.getEmergencyContactName() != null) med.setEmergencyContactName(request.getEmergencyContactName());
        if (request.getEmergencyContactPhone() != null) med.setEmergencyContactPhone(request.getEmergencyContactPhone());
        if (request.getEmergencyContactRelation() != null) med.setEmergencyContactRelation(request.getEmergencyContactRelation());
        if (request.getHeight() != null) med.setHeight(request.getHeight());
        if (request.getWeight() != null) med.setWeight(request.getWeight());
        if (request.getBloodType() != null) med.setBloodType(request.getBloodType());
        if (request.getSmokingStatus() != null) med.setSmokingStatus(request.getSmokingStatus());
        if (request.getAlcoholUse() != null) med.setAlcoholUse(request.getAlcoholUse());
        if (request.getExerciseFrequency() != null) med.setExerciseFrequency(request.getExerciseFrequency());
        if (request.getCurrentMedications() != null) med.setCurrentMedications(request.getCurrentMedications());
        if (request.getAllergies() != null) med.setAllergies(request.getAllergies());
        if (request.getFamilyHistory() != null) med.setFamilyHistory(request.getFamilyHistory());
        if (request.getAdditionalNotes() != null) med.setAdditionalNotes(request.getAdditionalNotes());
        if (request.getConditionsOther() != null) med.setConditionsOther(request.getConditionsOther());
        if (request.getSurgeriesOther() != null) med.setSurgeriesOther(request.getSurgeriesOther());
    }

    private String findOrganizationName(UUID orgId) {
        if (orgId == null) return "Unknown Organization";
        return organizationRepository.findById(orgId).map(Organization::getName).orElse("Unknown Organization");
    }

    private UUID getOrganizationIdForUser(User user) {
        if ("PATIENT".equalsIgnoreCase(user.getRole())) {
            return patientRepository.findByUserId(user.getId()).map(Patient::getOrganizationId).orElse(null);
        } else if ("DOCTOR".equalsIgnoreCase(user.getRole()) || "CLINICAL_STAFF".equalsIgnoreCase(user.getRole())) {
            return practitionerRepository.findByUserId(user.getId()).map(Practitioner::getOrganizationId).orElse(null);
        }
        return null;
    }

    @Transactional
    public void deleteUser(@lombok.NonNull UUID userId) {
        User user = userRepository.findById(userId).orElseThrow();
        
        // Send goodbye email before deletion
        try {
            sendAccountDeletionEmail(user);
        } catch (Exception e) {
            log.warn("Failed to send account deletion email to {}: {}", user.getEmail(), e.getMessage());
            // We continue with deletion even if email fails - user experience vs system integrity
        }

        user.setActive(false);
        userRepository.save(user);
        try {
            // Soft delete: disable in Keycloak instead of hard deleting
            keycloakAdminService.updateUser(
                user.getId().toString(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhoneNumber(),
                false
            );
        } catch (Exception e) {
            user.setActive(true);
            userRepository.save(user);
            throw new RuntimeException("Keycloak deactivation failed. Rollback applied.", e);
        }
    }

    private void sendAccountDeletionEmail(User user) {
        UUID orgId = getOrganizationIdForUser(user);
        java.util.Map<String, String> variables = new java.util.HashMap<>();
        variables.put("firstName", user.getFirstName());
        
        notificationService.sendTemplatedEmail(
            orgId,
            "ACCOUNT_DELETION",
            user.getEmail(),
            variables
        );
    }

    public void resetPassword(@lombok.NonNull UUID userId) {
        User user = userRepository.findById(userId).orElseThrow();
        try {
            String tempPassword = keycloakAdminService.generateTemporaryPassword();
            keycloakAdminService.setPassword(user.getId().toString(), tempPassword, false);
            keycloakAdminService.updateUserAttribute(user.getId().toString(), "force_password_change", "true");
            keycloakAdminService.sendPasswordResetEmail(getOrganizationIdForUser(user), user.getEmail(), user.getFirstName(), tempPassword);
        } catch (Exception e) {
            throw new RuntimeException("Reset password failed: " + e.getMessage());
        }
    }

    public java.util.List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream().map(this::mapToResponse).toList();
    }

    public UserResponse getUserById(@lombok.NonNull UUID userId) {
        return userRepository.findById(userId).map(this::mapToResponse).orElseThrow();
    }

    private UserResponse mapToResponse(User user) {
        UUID orgId = getOrganizationIdForUser(user);
        String orgName = findOrganizationName(orgId);
        Patient patient = "PATIENT".equalsIgnoreCase(user.getRole()) ? patientRepository.findByUserId(user.getId()).orElse(null) : null;
        Practitioner practitioner = ("DOCTOR".equalsIgnoreCase(user.getRole()) || "CLINICAL_STAFF".equalsIgnoreCase(user.getRole())) 
                ? practitionerRepository.findByUserId(user.getId()).orElse(null) : null;
        
        UserResponse response = UserResponse.fromEntity(user, orgName, orgId, patient, practitioner);
        
        // Use flag from Business DB (most reliable)
        boolean requireUpdate = user.isRequirePasswordUpdate();
        
        // Fallback check to Keycloak attributes/actions for legacy/sync purposes (optional)
        if (!requireUpdate) {
            java.util.Map<String, java.util.List<String>> attributes = keycloakAdminService.getAttributes(user.getId().toString());
            if (attributes != null && attributes.containsKey("force_password_change")) {
                requireUpdate = "true".equalsIgnoreCase(attributes.get("force_password_change").get(0));
            }

            if (!requireUpdate) {
                java.util.List<String> requiredActions = keycloakAdminService.getRequiredActions(user.getId().toString());
                if (requiredActions != null && requiredActions.contains("UPDATE_PASSWORD")) {
                    requireUpdate = true;
                }
            }
        }

        response.setRequirePasswordUpdate(requireUpdate);
        
        return response;
    }

    public void completeFirstLoginPasswordSetup(String email, String newPassword) {
        User user = userRepository.findByEmail(email).orElseThrow();
        keycloakAdminService.setPassword(user.getId().toString(), newPassword, false);
        keycloakAdminService.updateUserAttribute(user.getId().toString(), "force_password_change", "false");
        keycloakAdminService.removeRequiredAction(user.getId().toString(), "UPDATE_PASSWORD");
        
        // Unset flag in Business DB
        user.setRequirePasswordUpdate(false);
        userRepository.save(user);
    }
}
