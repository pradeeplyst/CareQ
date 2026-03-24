package com.careq.sso.service;

import com.careq.sso.model.Organization;
import com.careq.sso.model.SystemConfig;
import com.careq.sso.repository.SystemConfigRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Service to initialize default system configuration for organizations
 */
@Service
@Slf4j
public class SystemConfigInitializationService {

    @Autowired
    private SystemConfigRepository systemConfigRepository;

    /**
     * Initialize default system configuration for a new organization
     * This is called automatically when an organization is created
     * 
     * @param organization The newly created organization
     */
    @Transactional
    public void initializeDefaultConfig(Organization organization) {
        UUID orgId = organization.getId();

        log.info("Initializing default system configuration for organization: {} (ID: {})",
                organization.getName(), orgId);

        List<SystemConfig> configs = new ArrayList<>();

        // 1. ORG_NAME - Use the organization's name
        configs.add(createConfig(orgId, "ORG_NAME", organization.getName(),
                "Organization display name used in emails and notifications", "BRANDING", "STRING"));

        // 2. SUPPORT_EMAIL - Use organization email or default
        String supportEmail = organization.getEmail() != null ? organization.getEmail() : "support@careq.com";
        configs.add(createConfig(orgId, "SUPPORT_EMAIL", supportEmail,
                "Support email address for user inquiries", "EMAIL", "EMAIL"));

        // 3. DOMAIN_LINK - Default to localhost for development
        configs.add(createConfig(orgId, "DOMAIN_LINK", "http://localhost:5173",
                "Base domain URL for the application", "GENERAL", "URL"));

        // 4. LOGO_URL - Default placeholder
        configs.add(createConfig(orgId, "LOGO_URL", "https://careq.example.com/logo.png",
                "Organization logo URL for email headers", "BRANDING", "URL"));

        // 5. PRIMARY_COLOR - Default brand color
        configs.add(createConfig(orgId, "PRIMARY_COLOR", "#0066CC",
                "Primary brand color for emails", "BRANDING", "STRING"));

        // Save all configs (using ON CONFLICT logic via repository)
        for (SystemConfig config : configs) {
            // Check if config already exists
            if (!systemConfigRepository.findByOrganizationIdAndConfigKey(orgId, config.getConfigKey()).isPresent()) {
                systemConfigRepository.save(config);
                log.info("Created system config: {} = {} for organization: {}",
                        config.getConfigKey(), config.getConfigValue(), organization.getName());
            } else {
                log.debug("System config already exists: {} for organization: {}",
                        config.getConfigKey(), organization.getName());
            }
        }

        log.info("Successfully initialized {} system config entries for organization: {}",
                configs.size(), organization.getName());
    }

    /**
     * Helper method to create a SystemConfig object
     */
    private SystemConfig createConfig(UUID orgId, String key, String value,
            String description, String category, String dataType) {
        SystemConfig config = new SystemConfig();
        config.setOrganizationId(orgId);
        config.setConfigKey(key);
        config.setConfigValue(value);
        config.setDescription(description);
        config.setCategory(category);
        config.setDataType(dataType);
        config.setActive(true);
        return config;
    }

    /**
     * Update a specific system config value
     */
    @Transactional
    public void updateConfig(UUID organizationId, String configKey, String newValue) {
        SystemConfig config = systemConfigRepository
                .findByOrganizationIdAndConfigKey(organizationId, configKey)
                .orElseThrow(() -> new IllegalArgumentException(
                        "System config not found: " + configKey + " for organization: " + organizationId));

        config.setConfigValue(newValue);
        systemConfigRepository.save(config);

        log.info("Updated system config: {} = {} for organization: {}",
                configKey, newValue, organizationId);
    }
}
