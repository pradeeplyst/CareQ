package com.careq.sso.service;

import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.*;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.GroupRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import jakarta.ws.rs.core.Response;

@Service
public class KeycloakService {

    @Autowired
    private Keycloak keycloak;

    @Value("${keycloak.realm}")
    private String realm;

    // --- USERS ---

    public String createUser(UserRepresentation user, String password) {
        user.setEnabled(true);
        user.setEmailVerified(true);

        CredentialRepresentation credential = new CredentialRepresentation();
        credential.setType(CredentialRepresentation.PASSWORD);
        credential.setValue(password);
        credential.setTemporary(true);
        user.setCredentials(Collections.singletonList(credential));

        // Enforce password update on first login
        user.setRequiredActions(Collections.singletonList("UPDATE_PASSWORD"));

        UsersResource usersResource = keycloak.realm(realm).users();
        try (Response response = usersResource.create(user)) {
            if (response.getStatus() == 201) {
                return getCreatedId(response);
            } else {
                throw new RuntimeException("Failed to create user: " + response.getStatusInfo());
            }
        }
    }

    public void updateUser(String userId, UserRepresentation userRep) {
        keycloak.realm(realm).users().get(userId).update(userRep);
    }

    public void deleteUser(String userId) {
        keycloak.realm(realm).users().get(userId).remove();
    }

    public UserRepresentation getUser(String userId) {
        return keycloak.realm(realm).users().get(userId).toRepresentation();
    }

    // --- ROLES ---

    public void createRole(String roleName) {
        RoleRepresentation role = new RoleRepresentation();
        role.setName(roleName);
        keycloak.realm(realm).roles().create(role);
    }

    public void deleteRole(String roleName) {
        keycloak.realm(realm).roles().deleteRole(roleName);
    }

    public void assignRoleToUser(String userId, String roleName) {
        UserResource userResource = keycloak.realm(realm).users().get(userId);
        RoleRepresentation role = keycloak.realm(realm).roles().get(roleName).toRepresentation();
        userResource.roles().realmLevel().add(Collections.singletonList(role));
    }

    // --- GROUPS ---

    public String createGroup(String groupName) {
        GroupRepresentation group = new GroupRepresentation();
        group.setName(groupName);
        try (Response response = keycloak.realm(realm).groups().add(group)) {
            if (response.getStatus() == 201) {
                return getCreatedId(response);
            }
            throw new RuntimeException("Failed to create group");
        }
    }

    public void deleteGroup(String groupId) {
        keycloak.realm(realm).groups().group(groupId).remove();
    }

    // --- CLIENTS ---

    public String createClient(ClientRepresentation client) {
        try (Response response = keycloak.realm(realm).clients().create(client)) {
            if (response.getStatus() == 201) {
                return getCreatedId(response);
            }
            throw new RuntimeException("Failed to create client");
        }
    }

    public void deleteClient(String clientUuid) {
        keycloak.realm(realm).clients().get(clientUuid).remove();
    }

    // Utility
    public void updatePassword(String email, String newPassword) {
        UsersResource usersResource = keycloak.realm(realm).users();
        List<UserRepresentation> users = usersResource.searchByEmail(email, true);
        if (users.isEmpty())
            throw new RuntimeException("User not found");

        CredentialRepresentation cred = new CredentialRepresentation();
        cred.setType(CredentialRepresentation.PASSWORD);
        cred.setValue(newPassword);
        cred.setTemporary(false);

        usersResource.get(users.get(0).getId()).resetPassword(cred);
    }

    private String getCreatedId(Response response) {
        String path = response.getLocation().getPath();
        return path.substring(path.lastIndexOf("/") + 1);
    }
}
