package com.careq.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePatientRequest {
    private UUID organizationId;
    private String firstName;
    private String lastName;
    private String phoneNumber;
    private String email;
    // Role will be set to "PATIENT" in service layer
}
