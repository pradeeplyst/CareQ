package com.careq.sso.repository;

import com.careq.sso.model.SystemConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SystemConfigRepository extends JpaRepository<SystemConfig, UUID> {

    // Find all active configs for an organization
    List<SystemConfig> findByOrganizationIdAndIsActive(UUID organizationId, boolean isActive);

    // Find specific config by key
    Optional<SystemConfig> findByOrganizationIdAndConfigKey(UUID organizationId, String configKey);

    // Find configs by category
    List<SystemConfig> findByOrganizationIdAndCategory(UUID organizationId, String category);

    // Find all configs for organization
    List<SystemConfig> findByOrganizationId(UUID organizationId);
}
