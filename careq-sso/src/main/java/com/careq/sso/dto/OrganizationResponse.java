package com.careq.sso.dto;

import com.careq.sso.model.Organization;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationResponse {
    private UUID id;
    private String name;
    private String code;
    private String address;
    private String city;
    private String province;
    private String postalCode;
    private String country;
    private String phoneNumber;
    private String email;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static OrganizationResponse fromEntity(Organization org) {
        return OrganizationResponse.builder()
                .id(org.getId())
                .name(org.getName())
                .code(org.getCode())
                .address(org.getAddress())
                .city(org.getCity())
                .province(org.getProvince())
                .postalCode(org.getPostalCode())
                .country(org.getCountry())
                .phoneNumber(org.getPhoneNumber())
                .email(org.getEmail())
                .isActive(org.isActive())
                .createdAt(org.getCreatedAt())
                .updatedAt(org.getUpdatedAt())
                .build();
    }
}
