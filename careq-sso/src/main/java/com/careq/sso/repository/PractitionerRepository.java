package com.careq.sso.repository;

import com.careq.sso.model.Practitioner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PractitionerRepository extends JpaRepository<Practitioner, UUID> {
    Optional<Practitioner> findByUserId(UUID userId);
    Optional<Practitioner> findByLicenseNumber(String licenseNumber);
    long countByOrganizationId(UUID organizationId);
    long countByOrganizationIdAndUserRole(UUID organizationId, String role);
}
