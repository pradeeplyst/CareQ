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
public class CreateDoctorRequest {
    private UUID organizationId;
    private String email;
    private String firstName;
    private String lastName;
    private String phoneNumber;
    // Role will be set to "DOCTOR" in service layer
}
