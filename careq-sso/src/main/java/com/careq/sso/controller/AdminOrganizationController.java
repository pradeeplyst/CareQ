package com.careq.sso.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.careq.sso.dto.CreateOrganizationRequest;
import com.careq.sso.dto.OrganizationResponse;
import com.careq.sso.model.Organization;
import com.careq.sso.repository.OrganizationRepository;
import com.careq.sso.service.SystemConfigInitializationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/admin/organizations")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class AdminOrganizationController {

    private final OrganizationRepository organizationRepository;
    private final com.careq.sso.repository.PatientRepository patientRepository;
    private final com.careq.sso.repository.PractitionerRepository practitionerRepository;
    private final SystemConfigInitializationService systemConfigInitService;

    /**
     * Create new organization (hospital)
     */
    @PostMapping
    public ResponseEntity<OrganizationResponse> createOrganization(
            @RequestBody CreateOrganizationRequest request) {

        log.info("Creating new organization: {}", request.getName());

        // Validate unique code
        if (organizationRepository.existsByCode(request.getCode())) {
            throw new RuntimeException("Organization code already exists: " + request.getCode());
        }

        // Create organization
        Organization organization = Organization.builder()
                .name(request.getName())
                .code(request.getCode())
                .address(request.getAddress())
                .city(request.getCity())
                .province(request.getProvince())
                .postalCode(request.getPostalCode())
                .country(request.getCountry() != null ? request.getCountry() : "Canada")
                .phoneNumber(request.getPhoneNumber())
                .email(request.getEmail())
                .isActive(true)
                .build();

        organization = organizationRepository.save(java.util.Objects.requireNonNull(organization));

        // Initialize default system configuration for this organization
        try {
            systemConfigInitService.initializeDefaultConfig(organization);
            log.info("System config initialized for organization: {}", organization.getId());
        } catch (Exception e) {
            log.error("Failed to initialize system config for organization: {}", organization.getId(), e);
            // Don't fail organization creation if config init fails
        }

        log.info("Organization created successfully: {}", organization.getId());

        return ResponseEntity.ok(OrganizationResponse.fromEntity(organization));
    }

    /**
     * Get all organizations
     */
    @GetMapping
    public ResponseEntity<List<OrganizationResponse>> getAllOrganizations() {

        log.info("Fetching all organizations");

        List<Organization> organizations = organizationRepository.findAll();

        return ResponseEntity.ok(
                organizations.stream()
                        .map(OrganizationResponse::fromEntity)
                        .toList());
    }

    /**
     * Get organization by ID
     */
    @GetMapping("/{organizationId}")
    public ResponseEntity<OrganizationResponse> getOrganization(
            @PathVariable @lombok.NonNull UUID organizationId) {

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new RuntimeException("Organization not found"));

        return ResponseEntity.ok(OrganizationResponse.fromEntity(organization));
    }

    /**
     * Update organization
     */
    @PutMapping("/{organizationId}")
    public ResponseEntity<OrganizationResponse> updateOrganization(
            @PathVariable @lombok.NonNull UUID organizationId,
            @RequestBody CreateOrganizationRequest request) {

        log.info("Updating organization: {}", organizationId);

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new RuntimeException("Organization not found"));

        // Update fields
        if (request.getCode() != null && !request.getCode().equals(organization.getCode())) {
            // Validate unique code if it's changing
            if (organizationRepository.existsByCode(request.getCode())) {
                throw new RuntimeException("Organization code already exists: " + request.getCode());
            }
            organization.setCode(request.getCode());
        }

        organization.setName(request.getName());
        organization.setAddress(request.getAddress());
        organization.setCity(request.getCity());
        organization.setProvince(request.getProvince());
        organization.setPostalCode(request.getPostalCode());
        organization.setCountry(request.getCountry());
        organization.setPhoneNumber(request.getPhoneNumber());
        organization.setEmail(request.getEmail());

        if (request.getIsActive() != null) {
            organization.setActive(request.getIsActive());
        }

        organization = organizationRepository.save(organization);

        log.info("Organization updated successfully: {}", organizationId);

        return ResponseEntity.ok(OrganizationResponse.fromEntity(organization));
    }

    /**
     * Delete organization (soft delete)
     */
    @DeleteMapping("/{organizationId}")
    public ResponseEntity<Void> deleteOrganization(@PathVariable @lombok.NonNull UUID organizationId) {

        log.info("Deleting organization: {}", organizationId);

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new RuntimeException("Organization not found"));

        // Soft delete
        organization.setActive(false);
        organizationRepository.save(organization);

        log.info("Organization deleted successfully: {}", organizationId);

        return ResponseEntity.noContent().build();
    }

    /**
     * Activate organization
     */
    @PostMapping("/{organizationId}/activate")
    public ResponseEntity<OrganizationResponse> activateOrganization(
            @PathVariable @lombok.NonNull UUID organizationId) {

        log.info("Activating organization: {}", organizationId);

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new RuntimeException("Organization not found"));

        organization.setActive(true);
        organization = organizationRepository.save(organization);

        log.info("Organization activated successfully: {}", organizationId);

        return ResponseEntity.ok(OrganizationResponse.fromEntity(organization));
    }

    /**
     * Get organization statistics
     */
    @GetMapping("/{organizationId}/stats")
    public ResponseEntity<Object> getOrganizationStats(@PathVariable UUID organizationId) {

        log.info("Fetching statistics for organization: {}", organizationId);

        long totalDoctors = practitionerRepository.countByOrganizationIdAndUserRole(organizationId, "DOCTOR");
        long totalPatients = patientRepository.countByOrganizationId(organizationId);
        long clinicalStaff = practitionerRepository.countByOrganizationIdAndUserRole(organizationId, "CLINICAL_STAFF");
        long totalUsers = totalDoctors + totalPatients + clinicalStaff;

        return ResponseEntity.ok(java.util.Map.of(
                "totalUsers", totalUsers,
                "totalDoctors", totalDoctors,
                "totalPatients", totalPatients,
                "clinicalStaff", clinicalStaff,
                "waitlistCount", 0, // Placeholder for future implementation
                "averageWaitTime", 0 // Placeholder for future implementation
        ));
    }
}
