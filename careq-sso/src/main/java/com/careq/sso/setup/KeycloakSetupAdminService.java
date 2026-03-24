package com.careq.sso.setup;

import com.careq.sso.setup.model.*;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.RolesResource;
import org.keycloak.admin.client.resource.ClientsResource;
import org.keycloak.representations.idm.*;
import org.keycloak.representations.userprofile.config.*;
import org.springframework.stereotype.Service;

import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;
import java.util.*;

/**
 * Service to interact with Keycloak Admin API for setup operations.
 * All operations are idempotent - safe to run multiple times.
 */
@Service
@Slf4j
public class KeycloakSetupAdminService {

    private final Keycloak keycloakAdmin;

    public KeycloakSetupAdminService(Keycloak keycloakAdmin) {
        this.keycloakAdmin = keycloakAdmin;
    }

    /**
     * Execute complete Keycloak setup from configuration.
     */
    public void setupKeycloak(KeycloakSetupConfig config) {
        log.info("Setting up Keycloak for environment: {}", config.getEnvironment());

        // 1. Create or update realm
        createOrUpdateRealm(config.getRealmConfig());

        // 2. Create or update clients
        if (config.getClients() != null && !config.getClients().isEmpty()) {
            for (ClientConfig clientConfig : config.getClients()) {
                createOrUpdateClient(config.getRealmConfig().getRealm(), clientConfig);
            }
        }

        // 3. Create roles
        if (config.getRoles() != null) {
            createRoles(config.getRealmConfig().getRealm(), config.getRoles());
        }

        // 4. Assign service account roles
        if (config.getRoles() != null && config.getRoles().getServiceAccountRoles() != null) {
            assignServiceAccountRoles(config.getRealmConfig().getRealm(), config.getClients(), config.getRoles());
        }

        // 5. Create initial users (if any)
        if (config.getUsers() != null && !config.getUsers().isEmpty()) {
            for (UserConfig userConfig : config.getUsers()) {
                createOrUpdateUser(config.getRealmConfig().getRealm(), userConfig);
            }
        }

        log.info("Keycloak setup completed for realm: {}", config.getRealmConfig().getRealm());
    }

    /**
     * Create or update realm (idempotent).
     */
    private void createOrUpdateRealm(RealmConfig config) {
        String realmName = config.getRealm();
        log.info("Creating/updating realm: {}", realmName);

        try {
            // Check if realm exists
            RealmResource realmResource = keycloakAdmin.realm(realmName);
            RealmRepresentation existingRealm = realmResource.toRepresentation();

            log.info("Realm '{}' already exists, updating configuration", realmName);

            // Update existing realm
            updateRealmRepresentation(existingRealm, config);
            realmResource.update(existingRealm);

        } catch (NotFoundException e) {
            // Realm doesn't exist, create it
            log.info("Realm '{}' not found, creating new realm", realmName);

            RealmRepresentation newRealm = new RealmRepresentation();
            newRealm.setRealm(realmName);
            updateRealmRepresentation(newRealm, config);

            keycloakAdmin.realms().create(newRealm);
            log.info("Realm '{}' created successfully", realmName);
        }

        // Setup User Profile attributes if configured
        if (config.getUserProfile() != null) {
            updateUserProfile(keycloakAdmin.realm(realmName), config.getUserProfile());
        }
    }

    /**
     * Update realm representation with configuration.
     */
    private void updateRealmRepresentation(RealmRepresentation realm, RealmConfig config) {
        if (config.getEnabled() != null)
            realm.setEnabled(config.getEnabled());
        if (config.getDisplayName() != null)
            realm.setDisplayName(config.getDisplayName());
        if (config.getDisplayNameHtml() != null)
            realm.setDisplayNameHtml(config.getDisplayNameHtml());
        if (config.getRegistrationAllowed() != null)
            realm.setRegistrationAllowed(config.getRegistrationAllowed());
        if (config.getRegistrationEmailAsUsername() != null)
            realm.setRegistrationEmailAsUsername(config.getRegistrationEmailAsUsername());
        if (config.getRememberMe() != null)
            realm.setRememberMe(config.getRememberMe());
        if (config.getVerifyEmail() != null)
            realm.setVerifyEmail(config.getVerifyEmail());
        if (config.getLoginWithEmailAllowed() != null)
            realm.setLoginWithEmailAllowed(config.getLoginWithEmailAllowed());
        if (config.getDuplicateEmailsAllowed() != null)
            realm.setDuplicateEmailsAllowed(config.getDuplicateEmailsAllowed());
        if (config.getResetPasswordAllowed() != null)
            realm.setResetPasswordAllowed(config.getResetPasswordAllowed());
        if (config.getEditUsernameAllowed() != null)
            realm.setEditUsernameAllowed(config.getEditUsernameAllowed());
        if (config.getBruteForceProtected() != null)
            realm.setBruteForceProtected(config.getBruteForceProtected());
        if (config.getPermanentLockout() != null)
            realm.setPermanentLockout(config.getPermanentLockout());
        if (config.getMaxFailureWaitSeconds() != null)
            realm.setMaxFailureWaitSeconds(config.getMaxFailureWaitSeconds());
        if (config.getMinimumQuickLoginWaitSeconds() != null)
            realm.setMinimumQuickLoginWaitSeconds(config.getMinimumQuickLoginWaitSeconds());
        if (config.getWaitIncrementSeconds() != null)
            realm.setWaitIncrementSeconds(config.getWaitIncrementSeconds());
        if (config.getQuickLoginCheckMilliSeconds() != null)
            realm.setQuickLoginCheckMilliSeconds(config.getQuickLoginCheckMilliSeconds());
        if (config.getMaxDeltaTimeSeconds() != null)
            realm.setMaxDeltaTimeSeconds(config.getMaxDeltaTimeSeconds());
        if (config.getFailureFactor() != null)
            realm.setFailureFactor(config.getFailureFactor());
        if (config.getAccessTokenLifespan() != null)
            realm.setAccessTokenLifespan(config.getAccessTokenLifespan());
        if (config.getSsoSessionIdleTimeout() != null)
            realm.setSsoSessionIdleTimeout(config.getSsoSessionIdleTimeout());
        if (config.getSsoSessionMaxLifespan() != null)
            realm.setSsoSessionMaxLifespan(config.getSsoSessionMaxLifespan());
        if (config.getOfflineSessionIdleTimeout() != null)
            realm.setOfflineSessionIdleTimeout(config.getOfflineSessionIdleTimeout());
        if (config.getAccessCodeLifespan() != null)
            realm.setAccessCodeLifespan(config.getAccessCodeLifespan());
        if (config.getAccessCodeLifespanUserAction() != null)
            realm.setAccessCodeLifespanUserAction(config.getAccessCodeLifespanUserAction());
        if (config.getAccessCodeLifespanLogin() != null)
            realm.setAccessCodeLifespanLogin(config.getAccessCodeLifespanLogin());
        if (config.getPasswordPolicy() != null)
            realm.setPasswordPolicy(config.getPasswordPolicy());
    }

    /**
     * Update User Profile configuration (Declarative User Profile).
     */
    private void updateUserProfile(RealmResource realmResource, UserProfileConfig config) {
        log.info("Updating User Profile configuration for realm");

        try {
            UPConfig upConfig = realmResource.users().userProfile().getConfiguration();
            if (upConfig == null) {
                upConfig = new UPConfig();
            }

            List<UPAttribute> currentAttributes = upConfig.getAttributes();
            if (currentAttributes == null) {
                currentAttributes = new ArrayList<>();
            }

            // Create a list for the new configuration
            List<UPAttribute> newAttributes = new ArrayList<>();

            // Standard attributes we should always keep if they are present in Keycloak's
            // defaults
            Set<String> standardAttributes = Set.of("username", "email", "firstName", "lastName");

            for (UserProfileAttributeConfig attrConfig : config.getAttributes()) {
                // Find existing or create new
                UPAttribute attribute = currentAttributes.stream()
                        .filter(a -> a.getName().equals(attrConfig.getName()))
                        .findFirst()
                        .orElseGet(() -> {
                            UPAttribute a = new UPAttribute();
                            a.setName(attrConfig.getName());
                            return a;
                        });

                updateAttributeDetails(attribute, attrConfig);
                newAttributes.add(attribute);
            }

            // Optionally: Keep standard attributes if they were already there but not in
            // our config
            for (UPAttribute existing : currentAttributes) {
                if (standardAttributes.contains(existing.getName()) &&
                        newAttributes.stream().noneMatch(a -> a.getName().equals(existing.getName()))) {
                    newAttributes.add(existing);
                }
            }

            upConfig.setAttributes(newAttributes);
            realmResource.users().userProfile().update(upConfig);
            log.info("User Profile configuration updated successfully");

        } catch (Exception e) {
            log.error("Failed to update User Profile configuration: {}", e.getMessage());
            // Don't fail the whole setup if user profile fails (might be version issues)
        }
    }

    private void updateAttributeDetails(UPAttribute attribute,
            UserProfileAttributeConfig attrConfig) {
        attribute.setDisplayName(attrConfig.getDisplayName());
        attribute.setValidations(attrConfig.getValidations());
        attribute.setAnnotations(attrConfig.getAnnotations());
        attribute.setGroup(attrConfig.getGroup());

        if (attrConfig.getPermissions() != null) {
            UPAttributePermissions permissions = new UPAttributePermissions();
            permissions.setView(attrConfig.getPermissions().getView());
            permissions.setEdit(attrConfig.getPermissions().getEdit());
            attribute.setPermissions(permissions);
        }
    }

    /**
     * Create or update client (idempotent).
     */
    private void createOrUpdateClient(String realmName, ClientConfig config) {
        log.info("Creating/updating client: {} in realm: {}", config.getClientId(), realmName);

        RealmResource realmResource = keycloakAdmin.realm(realmName);
        ClientsResource clientsResource = realmResource.clients();

        // Check if client exists
        List<ClientRepresentation> existingClients = clientsResource.findByClientId(config.getClientId());

        if (!existingClients.isEmpty()) {
            // Update existing client
            ClientRepresentation existingClient = existingClients.get(0);
            log.info("Client '{}' already exists, updating configuration", config.getClientId());

            updateClientRepresentation(existingClient, config);
            clientsResource.get(existingClient.getId()).update(existingClient);

        } else {
            // Create new client
            log.info("Client '{}' not found, creating new client", config.getClientId());

            ClientRepresentation newClient = new ClientRepresentation();
            newClient.setClientId(config.getClientId());
            updateClientRepresentation(newClient, config);

            Response response = clientsResource.create(newClient);
            response.close();
            log.info("Client '{}' created successfully", config.getClientId());
        }
    }

    /**
     * Update client representation with configuration.
     */
    private void updateClientRepresentation(ClientRepresentation client, ClientConfig config) {
        if (config.getSecret() != null)
            client.setSecret(config.getSecret());
        if (config.getEnabled() != null)
            client.setEnabled(config.getEnabled());
        if (config.getPublicClient() != null)
            client.setPublicClient(config.getPublicClient());
        if (config.getServiceAccountsEnabled() != null)
            client.setServiceAccountsEnabled(config.getServiceAccountsEnabled());
        if (config.getDirectAccessGrantsEnabled() != null)
            client.setDirectAccessGrantsEnabled(config.getDirectAccessGrantsEnabled());
        if (config.getRedirectUris() != null)
            client.setRedirectUris(config.getRedirectUris());
        if (config.getWebOrigins() != null)
            client.setWebOrigins(config.getWebOrigins());
        if (config.getStandardFlowEnabled() != null)
            client.setStandardFlowEnabled(config.getStandardFlowEnabled());
        if (config.getImplicitFlowEnabled() != null)
            client.setImplicitFlowEnabled(config.getImplicitFlowEnabled());
        if (config.getAuthorizationServicesEnabled() != null)
            client.setAuthorizationServicesEnabled(config.getAuthorizationServicesEnabled());
        if (config.getFullScopeAllowed() != null)
            client.setFullScopeAllowed(config.getFullScopeAllowed());
        if (config.getProtocol() != null)
            client.setProtocol(config.getProtocol());
        if (config.getAttributes() != null)
            client.setAttributes(config.getAttributes());
    }

    /**
     * Create realm and client roles (idempotent).
     */
    private void createRoles(String realmName, RoleConfig roleConfig) {
        log.info("Creating roles in realm: {}", realmName);

        RealmResource realmResource = keycloakAdmin.realm(realmName);

        // Create realm roles
        if (roleConfig.getRealm() != null) {
            RolesResource rolesResource = realmResource.roles();
            for (String roleName : roleConfig.getRealm()) {
                createRealmRole(rolesResource, roleName);
            }
        }

        // Create client roles
        if (roleConfig.getClient() != null) {
            for (Map.Entry<String, List<String>> entry : roleConfig.getClient().entrySet()) {
                String clientId = entry.getKey();
                List<String> roles = entry.getValue();
                createClientRoles(realmResource, clientId, roles);
            }
        }
    }

    /**
     * Create realm role (idempotent).
     */
    private void createRealmRole(RolesResource rolesResource, String roleName) {
        try {
            rolesResource.get(roleName).toRepresentation();
            log.debug("Realm role '{}' already exists", roleName);
        } catch (NotFoundException e) {
            RoleRepresentation role = new RoleRepresentation();
            role.setName(roleName);
            rolesResource.create(role);
            log.info("Created realm role: {}", roleName);
        }
    }

    /**
     * Create client roles (idempotent).
     */
    private void createClientRoles(RealmResource realmResource, String clientId, List<String> roles) {
        List<ClientRepresentation> clients = realmResource.clients().findByClientId(clientId);
        if (clients.isEmpty()) {
            log.warn("Client '{}' not found, skipping client roles creation", clientId);
            return;
        }

        String clientUuid = clients.get(0).getId();
        RolesResource clientRolesResource = realmResource.clients().get(clientUuid).roles();

        for (String roleName : roles) {
            try {
                clientRolesResource.get(roleName).toRepresentation();
                log.debug("Client role '{}' already exists for client '{}'", roleName, clientId);
            } catch (NotFoundException e) {
                RoleRepresentation role = new RoleRepresentation();
                role.setName(roleName);
                clientRolesResource.create(role);
                log.info("Created client role '{}' for client '{}'", roleName, clientId);
            }
        }
    }

    /**
     * Assign service account roles to clients (idempotent).
     */
    private void assignServiceAccountRoles(String realmName, List<ClientConfig> clients, RoleConfig roleConfig) {
        if (roleConfig.getServiceAccountRoles() == null || clients == null) {
            return;
        }

        log.info("Assigning service account roles in realm: {}", realmName);

        RealmResource realmResource = keycloakAdmin.realm(realmName);

        for (ClientConfig clientConfig : clients) {
            if (Boolean.TRUE.equals(clientConfig.getServiceAccountsEnabled())) {
                assignServiceAccountRolesToClient(realmResource, clientConfig.getClientId(),
                        roleConfig.getServiceAccountRoles());
            }
        }
    }

    /**
     * Assign service account roles to a specific client.
     */
    private void assignServiceAccountRolesToClient(RealmResource realmResource, String clientId,
            Map<String, List<String>> serviceAccountRoles) {
        List<ClientRepresentation> clients = realmResource.clients().findByClientId(clientId);
        if (clients.isEmpty()) {
            log.warn("Client '{}' not found, skipping service account roles assignment", clientId);
            return;
        }

        ClientRepresentation client = clients.get(0);

        // Get service account user
        UserRepresentation serviceAccountUser = realmResource.clients().get(client.getId()).getServiceAccountUser();

        for (Map.Entry<String, List<String>> entry : serviceAccountRoles.entrySet()) {
            String targetClientId = entry.getKey();
            List<String> roleNames = entry.getValue();

            // Get target client
            List<ClientRepresentation> targetClients = realmResource.clients().findByClientId(targetClientId);
            if (targetClients.isEmpty()) {
                log.warn("Target client '{}' not found for service account roles", targetClientId);
                continue;
            }

            String targetClientUuid = targetClients.get(0).getId();

            // Get roles
            List<RoleRepresentation> rolesToAssign = new ArrayList<>();
            for (String roleName : roleNames) {
                try {
                    RoleRepresentation role = realmResource.clients().get(targetClientUuid).roles().get(roleName)
                            .toRepresentation();
                    rolesToAssign.add(role);
                } catch (NotFoundException e) {
                    log.warn("Role '{}' not found in client '{}'", roleName, targetClientId);
                }
            }

            if (!rolesToAssign.isEmpty()) {
                realmResource.users().get(serviceAccountUser.getId()).roles().clientLevel(targetClientUuid)
                        .add(rolesToAssign);
                log.info("Assigned service account roles to client '{}': {}", clientId, roleNames);
            }
        }
    }

    /**
     * Create or update user (idempotent).
     */
    private void createOrUpdateUser(String realmName, UserConfig config) {
        log.info("Creating/updating user: {} in realm: {}", config.getUsername(), realmName);

        RealmResource realmResource = keycloakAdmin.realm(realmName);

        // Check if user exists
        List<UserRepresentation> existingUsers = realmResource.users().search(config.getUsername(), true);

        if (!existingUsers.isEmpty()) {
            log.info("User '{}' already exists, skipping creation", config.getUsername());
            return;
        }

        // Create new user
        UserRepresentation newUser = new UserRepresentation();
        newUser.setUsername(config.getUsername());
        newUser.setEmail(config.getEmail());
        newUser.setFirstName(config.getFirstName());
        newUser.setLastName(config.getLastName());
        newUser.setEnabled(config.getEnabled() != null ? config.getEnabled() : true);
        newUser.setEmailVerified(config.getEmailVerified() != null ? config.getEmailVerified() : false);

        if (config.getAttributes() != null) {
            newUser.setAttributes(config.getAttributes());
        }

        Response response = realmResource.users().create(newUser);

        if (response.getStatus() == 201) {
            String userId = response.getLocation().getPath().replaceAll(".*/([^/]+)$", "$1");

            // Set password if provided
            if (config.getPassword() != null) {
                CredentialRepresentation credential = new CredentialRepresentation();
                credential.setType(CredentialRepresentation.PASSWORD);
                credential.setValue(config.getPassword());
                credential.setTemporary(config.getTemporary() != null ? config.getTemporary() : false);
                realmResource.users().get(userId).resetPassword(credential);
            }

            // Assign realm roles if provided
            if (config.getRealmRoles() != null && !config.getRealmRoles().isEmpty()) {
                List<RoleRepresentation> rolesToAdd = new ArrayList<>();
                for (String roleName : config.getRealmRoles()) {
                    try {
                        rolesToAdd.add(realmResource.roles().get(roleName).toRepresentation());
                    } catch (NotFoundException e) {
                        log.warn("Realm role '{}' not found, skipping assignment for user '{}'", roleName,
                                config.getUsername());
                    }
                }
                if (!rolesToAdd.isEmpty()) {
                    realmResource.users().get(userId).roles().realmLevel().add(rolesToAdd);
                    log.info("Assigned realm roles {} to user '{}'", config.getRealmRoles(), config.getUsername());
                }
            }

            // Assign client roles if provided
            if (config.getClientRoles() != null && !config.getClientRoles().isEmpty()) {
                for (Map.Entry<String, List<String>> entry : config.getClientRoles().entrySet()) {
                    String clientId = entry.getKey();
                    List<String> roleNames = entry.getValue();

                    List<ClientRepresentation> clients = realmResource.clients().findByClientId(clientId);
                    if (clients.isEmpty()) {
                        log.warn("Client '{}' not found, skipping client roles assignment for user '{}'", clientId,
                                config.getUsername());
                        continue;
                    }

                    String clientUuid = clients.get(0).getId();
                    List<RoleRepresentation> clientRolesToAdd = new ArrayList<>();
                    for (String roleName : roleNames) {
                        try {
                            clientRolesToAdd.add(
                                    realmResource.clients().get(clientUuid).roles().get(roleName).toRepresentation());
                        } catch (NotFoundException e) {
                            log.warn("Client role '{}' not found for client '{}', skipping for user '{}'", roleName,
                                    clientId, config.getUsername());
                        }
                    }

                    if (!clientRolesToAdd.isEmpty()) {
                        realmResource.users().get(userId).roles().clientLevel(clientUuid).add(clientRolesToAdd);
                        log.info("Assigned client roles {} for client '{}' to user '{}'", roleNames, clientId,
                                config.getUsername());
                    }
                }
            }

            log.info("User '{}' created successfully", config.getUsername());
        } else {
            log.error("Failed to create user '{}': {}", config.getUsername(), response.getStatusInfo());
        }

        response.close();
    }
}
