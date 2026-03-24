package com.careq.sso.setup;

import com.careq.sso.setup.model.KeycloakSetupConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Service to read and parse Keycloak setup configuration from JSON file.
 * Supports environment variable substitution using ${VAR_NAME} syntax.
 */
@Service
@Slf4j
public class KeycloakSetupService {

    private final ObjectMapper objectMapper;
    private final KeycloakSetupAdminService keycloakSetupAdminService;

    @Value("${keycloak.setup.config:}")
    private String setupConfigPath;

    public KeycloakSetupService(ObjectMapper objectMapper, KeycloakSetupAdminService keycloakSetupAdminService) {
        this.objectMapper = objectMapper;
        this.keycloakSetupAdminService = keycloakSetupAdminService;
    }

    /**
     * Execute the Keycloak setup process.
     */
    public void executeSetup() {
        try {
            log.info("Starting Keycloak setup from configuration file: {}", setupConfigPath);

            // Read and parse setup configuration
            KeycloakSetupConfig config = readSetupConfig();

            log.info("Loaded setup configuration for environment: {}", config.getEnvironment());

            // Execute setup via admin service
            keycloakSetupAdminService.setupKeycloak(config);

            log.info("Keycloak setup completed successfully");

        } catch (Exception e) {
            log.error("Failed to execute Keycloak setup", e);
            throw new RuntimeException("Keycloak setup failed: " + e.getMessage(), e);
        }
    }

    /**
     * Read and parse the setup configuration file.
     */
    private KeycloakSetupConfig readSetupConfig() throws IOException {
        if (setupConfigPath == null || setupConfigPath.isEmpty()) {
            throw new IllegalArgumentException("Setup config path not specified. Use --keycloak.setup.config=<path>");
        }

        File configFile = new File(setupConfigPath);
        if (!configFile.exists()) {
            throw new IllegalArgumentException("Setup config file not found: " + setupConfigPath);
        }

        log.info("Reading setup configuration from: {}", configFile.getAbsolutePath());

        // Read file content
        String jsonContent = new String(java.nio.file.Files.readAllBytes(configFile.toPath()));

        // Substitute environment variables
        jsonContent = substituteEnvironmentVariables(jsonContent);

        // Parse JSON
        return objectMapper.readValue(jsonContent, KeycloakSetupConfig.class);
    }

    /**
     * Substitute environment variables in the format ${VAR_NAME}.
     */
    private String substituteEnvironmentVariables(String content) {
        Pattern pattern = Pattern.compile("\\$\\{([^}]+)\\}");
        Matcher matcher = pattern.matcher(content);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            String varName = matcher.group(1);
            String varValue = System.getenv(varName);

            if (varValue == null) {
                log.warn("Environment variable not found: {}. Using placeholder.", varName);
                varValue = "${" + varName + "}"; // Keep original if not found
            } else {
                log.debug("Substituted environment variable: {}", varName);
            }

            matcher.appendReplacement(result, Matcher.quoteReplacement(varValue));
        }
        matcher.appendTail(result);

        return result.toString();
    }
}
