package com.careq.sso.setup;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * CommandLineRunner to execute Keycloak setup on application startup.
 * Only runs when keycloak.setup.enabled=true.
 */
@Component
@Slf4j
public class KeycloakSetupRunner implements CommandLineRunner {

    private final KeycloakSetupService keycloakSetupService;

    @Value("${keycloak.setup.enabled:false}")
    private boolean setupEnabled;

    public KeycloakSetupRunner(KeycloakSetupService keycloakSetupService) {
        this.keycloakSetupService = keycloakSetupService;
    }

    @Override
    public void run(String... args) {
        if (!setupEnabled) {
            log.info("Keycloak setup is disabled. Skipping setup.");
            return;
        }

        log.info("=".repeat(80));
        log.info("KEYCLOAK AUTO-SETUP ENABLED");
        log.info("=".repeat(80));

        try {
            keycloakSetupService.executeSetup();

            log.info("=".repeat(80));
            log.info("KEYCLOAK SETUP COMPLETED SUCCESSFULLY");
            log.info("=".repeat(80));

        } catch (Exception e) {
            log.error("=".repeat(80));
            log.error("KEYCLOAK SETUP FAILED");
            log.error("=".repeat(80));
            log.error("Error: {}", e.getMessage(), e);

            // Don't fail application startup - allow it to continue
            log.warn("Application will continue startup despite setup failure");
        }
    }
}
