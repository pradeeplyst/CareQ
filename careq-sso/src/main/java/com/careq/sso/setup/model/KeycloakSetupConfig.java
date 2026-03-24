package com.careq.sso.setup.model;

import lombok.Data;
import java.util.List;

/**
 * Root configuration class for Keycloak setup.
 * Deserializes the setup.json file.
 */
@Data
public class KeycloakSetupConfig {
    private String environment;
    private RealmConfig realmConfig;
    private List<ClientConfig> clients;
    private RoleConfig roles;
    private List<UserConfig> users;
}
