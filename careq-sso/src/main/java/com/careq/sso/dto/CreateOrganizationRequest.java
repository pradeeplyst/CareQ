package com.careq.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateOrganizationRequest {
    private String name;
    private String code;

    // Location
    private String address;
    private String city;
    private String province;
    private String postalCode;
    private String country;

    // Contact
    private String phoneNumber;
    private String email;
    private Boolean isActive;
}
