package com.careq.sso.service;

import jakarta.ws.rs.core.Response;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.Map;

@Service
@Slf4j
public class KeycloakAdminService {

    @Autowired
    private Keycloak keycloak;

    @Autowired
    private NotificationServiceImpl notificationService;

    @Value("${keycloak.realm}")
    private String realm;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    /**
     * Create user in Keycloak
     */
    public UserCreationResult createUser(String email, String firstName, String lastName,
            String phoneNumber, String role, Boolean enabled) {

        String tempPassword = null; 

        log.info("Creating user in Keycloak: {}, enabled: {}", email, enabled);

        RealmResource realmResource = keycloak.realm(realm);
        UsersResource usersResource = realmResource.users();

        // Create user representation
        UserRepresentation user = new UserRepresentation();
        user.setUsername(email);
        user.setEmail(email);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEnabled(enabled != null ? enabled : true);
        user.setEmailVerified(true);
        user.setRequiredActions(List.of("UPDATE_PASSWORD"));

        // Set custom attributes (matching Keycloak's expected names)
        Map<String, List<String>> attributes = new HashMap<>();
        attributes.put("phone_number", List.of(phoneNumber));
        attributes.put("force_password_change", List.of("true"));
        user.setAttributes(attributes);

        // Create user
        Response response = usersResource.create(user);
        int status = response.getStatus();

        if (status == 409) {
            log.error("User already exists in Keycloak: {}", email);
            throw new RuntimeException("A user with this email email address already exists in Keycloak.");
        }

        if (status != 201) {
            String errorBody = "No error body";
            try {
                if (response.hasEntity()) {
                    errorBody = response.readEntity(String.class);
                }
            } catch (Exception e) {
                log.warn("Could not read error body from Keycloak: {}", e.getMessage());
            }
            log.error("Failed to create user in Keycloak. Status: {}, Error: {}", status, errorBody);
            throw new RuntimeException("Keycloak Error (" + status + "): " + errorBody);
        }

        // Get user ID from location header
        String locationHeader = response.getHeaderString("Location");
        if (locationHeader == null || locationHeader.isEmpty()) {
            log.error("Keycloak created user but didn't return Location header for: {}", email);
            throw new RuntimeException("Keycloak creation success but missing User ID reference.");
        }

        String userId = locationHeader.substring(locationHeader.lastIndexOf('/') + 1);
        log.info("User profile created in Keycloak with ID: {}", userId);

        try {
            // Set password (temporary = false to allow API login, we use
            // force_password_change attribute instead)
            tempPassword = generateTemporaryPassword();
            setPassword(userId, tempPassword, false);

            // Assign role
            assignRole(userId, role);

            log.info("User setup (password & roles) completed in Keycloak: {}", email);

            log.info("User setup (password & roles) completed in Keycloak: {}", email);
        } catch (Exception e) {
            log.error("CLEANUP: Deleting partially created user {} from Keycloak because setup failed: {}", userId,
                    e.getMessage());
            try {
                deleteUser(userId);
            } catch (Exception deleteEx) {
                log.error("CLEANUP FAILED: Could not delete user {} from Keycloak: {}", userId, deleteEx.getMessage());
            }
            throw e; // Re-throw to trigger DB rollback
        }

        return new UserCreationResult(userId, tempPassword);
    }

    public record UserCreationResult(String userId, String temporaryPassword) {}

    /**
     * Set user password
     */
    public void setPassword(String userId, String password, boolean temporary) {
        log.info("Setting password for user: {}", userId);

        try {
            RealmResource realmResource = keycloak.realm(realm);
            UserResource userResource = realmResource.users().get(userId);

            CredentialRepresentation credential = new CredentialRepresentation();
            credential.setType(CredentialRepresentation.PASSWORD);
            credential.setValue(password);
            credential.setTemporary(temporary);

            userResource.resetPassword(credential);
            log.info("Password set successfully for user: {}", userId);

        } catch (jakarta.ws.rs.WebApplicationException e) {
            String errorResponse = "Keycloak internal error";
            if (e.getResponse() != null && e.getResponse().hasEntity()) {
                try {
                    String rawBody = e.getResponse().readEntity(String.class);
                    // Attempt to parse JSON error from Keycloak
                    if (rawBody.contains("error_description")) {
                        // Simple manual extraction to avoid heavy dependencies if possible, 
                        // but since we have Jackson in Spring Boot:
                        com.fasterxml.jackson.databind.JsonNode node = new com.fasterxml.jackson.databind.ObjectMapper().readTree(rawBody);
                        if (node.has("error_description")) {
                            errorResponse = node.get("error_description").asText();
                        } else {
                            errorResponse = rawBody;
                        }
                    } else {
                        errorResponse = rawBody;
                    }
                } catch (Exception ex) {
                    errorResponse = "Error parsing Keycloak response: " + e.getMessage();
                }
            }
            log.error("Keycloak password reset failed for user {}: {}", userId, errorResponse);
            throw new RuntimeException(errorResponse);
        } catch (Exception e) {
            log.error("Failed to set password for user {}: {}", userId, e.getMessage());
            throw new RuntimeException(e.getMessage());
        }
    }

    /**
     * Assign role to user - handles auto-creation if role doesn't exist
     */
    public void assignRole(String userId, String roleName) {
        log.info("Assigning role {} to user: {}", roleName, userId);

        try {
            RealmResource realmResource = keycloak.realm(realm);
            UserResource userResource = realmResource.users().get(userId);

            // Try to get role, create if missing
            RoleRepresentation role;
            try {
                role = realmResource.roles().get(roleName).toRepresentation();
            } catch (jakarta.ws.rs.NotFoundException e) {
                log.info("Role {} not found, creating it...", roleName);
                RoleRepresentation newRole = new RoleRepresentation();
                newRole.setName(roleName);
                newRole.setDescription("Automatically created role: " + roleName);
                realmResource.roles().create(newRole);
                role = realmResource.roles().get(roleName).toRepresentation();
            }

            if (role == null) {
                log.error("Role not found in Keycloak even after creation attempt: {}", roleName);
                throw new RuntimeException("Role not found and could not be created: " + roleName);
            }

            // Assign role
            userResource.roles().realmLevel().add(List.of(role));
            log.info("Role assigned successfully: {}", roleName);
        } catch (Exception e) {
            log.error("Failed to assign role {} to user {}: {}", roleName, userId, e.getMessage());
            throw new RuntimeException("Failed to assign role in Keycloak: " + e.getMessage());
        }
    }

    /**
     * Update user in Keycloak
     */
    public void updateUser(String keycloakId, String firstName, String lastName,
            String email, String phoneNumber, Boolean enabled) {

        log.info("Updating user in Keycloak: {}", keycloakId);

        RealmResource realmResource = keycloak.realm(realm);
        UserResource userResource = realmResource.users().get(keycloakId);

        UserRepresentation user = userResource.toRepresentation();
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email);

        if (enabled != null) {
            user.setEnabled(enabled);
        }

        // Update attributes
        Map<String, List<String>> attributes = user.getAttributes();
        if (attributes == null) {
            attributes = new HashMap<>();
        }
        if (phoneNumber != null) {
            attributes.put("phone_number", List.of(phoneNumber));
        }
        user.setAttributes(attributes);

        userResource.update(user);

        log.info("User updated successfully in Keycloak: {}", keycloakId);
    }

    /**
     * Delete user from Keycloak
     */
    public void deleteUser(String keycloakId) {
        log.info("Deleting user from Keycloak: {}", keycloakId);

        RealmResource realmResource = keycloak.realm(realm);
        realmResource.users().delete(keycloakId);

        log.info("User deleted successfully from Keycloak: {}", keycloakId);
    }

    public Map<String, List<String>> getAttributes(String userId) {
        try {
            return keycloak.realm(realm).users().get(userId).toRepresentation().getAttributes();
        } catch (Exception e) {
            log.error("Failed to fetch attributes for user: {}", userId);
            return new HashMap<>();
        }
    }

    /**
     * Update user attribute (e.g., force_password_change)
     */
    public void updateUserAttribute(String keycloakId, String attributeName, String attributeValue) {
        log.info("Updating attribute {} for user: {}", attributeName, keycloakId);

        RealmResource realmResource = keycloak.realm(realm);
        UserResource userResource = realmResource.users().get(keycloakId);

        UserRepresentation user = userResource.toRepresentation();
        Map<String, List<String>> attributes = user.getAttributes();
        if (attributes == null) {
            attributes = new HashMap<>();
        }
        attributes.put(attributeName, List.of(attributeValue));
        user.setAttributes(attributes);

        userResource.update(user);

        log.info("Attribute updated successfully: {}", attributeName);
    }

    public List<String> getRequiredActions(String userId) {
        try {
            return keycloak.realm(realm).users().get(userId).toRepresentation().getRequiredActions();
        } catch (Exception e) {
            log.error("Failed to fetch required actions for user: {}", userId);
            return new ArrayList<>();
        }
    }

    public void removeRequiredAction(String userId, String action) {
        log.info("Removing required action {} from user: {}", action, userId);
        try {
            RealmResource realmResource = keycloak.realm(realm);
            UserResource userResource = realmResource.users().get(userId);
            UserRepresentation user = userResource.toRepresentation();
            
            List<String> actions = user.getRequiredActions();
            if (actions != null) {
                List<String> mutableActions = new ArrayList<>(actions);
                if (mutableActions.remove(action)) {
                    user.setRequiredActions(mutableActions);
                    userResource.update(user);
                    log.info("Required action {} removed successfully", action);
                }
            }
        } catch (Exception e) {
            log.error("Failed to remove required action {} for user: {}", action, userId);
        }
    }

    /**
     * Get user from Keycloak by ID (for verification in rollback scenarios)
     */
    public UserRepresentation getUserByKeycloakId(String keycloakId) {
        log.info("Retrieving user from Keycloak: {}", keycloakId);

        try {
            RealmResource realmResource = keycloak.realm(realm);
            UserResource userResource = realmResource.users().get(keycloakId);
            UserRepresentation user = userResource.toRepresentation();

            log.info("User retrieved successfully from Keycloak: {}", keycloakId);
            return user;

        } catch (Exception e) {
            log.error("Failed to retrieve user from Keycloak: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to retrieve user from Keycloak: " + e.getMessage(), e);
        }
    }

    /**
     * Generate temporary password
     */
    public String generateTemporaryPassword() {
        // Generate a strong temporary password meeting most policies:
        // 12 chars, Upper, Lower, Number, Special
        String uuid = UUID.randomUUID().toString().replace("-", "");
        return "Temp" + uuid.substring(0, 6) + "!" + new Random().nextInt(100);
    }


    /**
     * Send password reset email
     */
    public void sendPasswordResetEmail(UUID organizationId, String email, String firstName, String tempPassword) {
        log.info("Sending password reset email to: {}", email);

        Map<String, String> variables = new HashMap<>();
        variables.put("firstName", firstName);
        variables.put("temporaryPassword", tempPassword);
        variables.put("loginUrl", frontendUrl + "/login");
        variables.put("email", email);
        variables.put("role", "User"); // Default for now
        variables.put("setPasswordLink", "http://localhost:5173/login"); // Fallback for old templates

        notificationService.sendTemplatedEmail(
                organizationId,
                "SET_PASSWORD",
                email,
                variables);

        log.info("Password reset email sent successfully to: {}", email);
    }
}
