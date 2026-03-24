package com.careq.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRegistrationRequest {

    private UUID organizationId;
    private String email;
    private String firstName;
    private String lastName;
    private String phoneNumber;
    private String role; // PATIENT, DOCTOR, CLINICAL_STAFF, ADMIN, MOI

    // Note: Password is handled by Keycloak required actions
    // No self-registration with password in admin-driven architecture
}
