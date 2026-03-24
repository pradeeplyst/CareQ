package com.careq.sso.controller;

import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.careq.sso.dto.UserRegistrationRequest;
import com.careq.sso.dto.UserResponse;
import com.careq.sso.model.User;
import com.careq.sso.service.KeycloakService;
import com.careq.sso.service.UserService;

// ...existing code...

// Dedicated Admin Controller for Keycloak operations and user management
@RestController
@RequestMapping("/auth/admin")
// @PreAuthorize("hasRole('admin')") // In real app, secure this!
public class AdminController {

    @Autowired
    private KeycloakService keycloakService;

    @Autowired
    private UserService userService;

    // --- USER REGISTRATION (with Hospital Association) ---

    /**
     * Register a new user with hospital association
     * This creates the user in both Keycloak and CareQ database
     */
    @PostMapping("/users/register")
    public ResponseEntity<UserResponse> registerUser(@RequestBody UserRegistrationRequest request) {
        User user = userService.registerUserWithDTO(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(UserResponse.fromEntity(user));
    }

    // --- KEYCLOAK USER MANAGEMENT ---

    @PostMapping("/users")
    public String createUser(@RequestBody UserRepresentation userDto, @RequestParam String password) {
        return keycloakService.createUser(userDto, password);
    }

    @PutMapping("/users/{id}")
    public void updateUser(@PathVariable String id, @RequestBody UserRepresentation userDto) {
        keycloakService.updateUser(id, userDto);
    }

    @DeleteMapping("/users/{id}")
    public void deleteUser(@PathVariable String id) {
        keycloakService.deleteUser(id);
    }

    @PostMapping("/users/{id}/roles/{roleName}")
    public void assignRole(@PathVariable String id, @PathVariable String roleName) {
        keycloakService.assignRoleToUser(id, roleName);
    }

    // --- ROLES ---
    @PostMapping("/roles")
    public void createRole(@RequestParam String roleName) {
        keycloakService.createRole(roleName);
    }

    @DeleteMapping("/roles/{roleName}")
    public void deleteRole(@PathVariable String roleName) {
        keycloakService.deleteRole(roleName);
    }

    // --- GROUPS ---
    @PostMapping("/groups")
    public String createGroup(@RequestParam String groupName) {
        return keycloakService.createGroup(groupName);
    }

    @DeleteMapping("/groups/{id}")
    public void deleteGroup(@PathVariable String id) {
        keycloakService.deleteGroup(id);
    }

    // --- CLIENTS ---
    @PostMapping("/clients")
    public String createClient(@RequestBody ClientRepresentation client) {
        return keycloakService.createClient(client);
    }

    @DeleteMapping("/clients/{id}")
    public void deleteClient(@PathVariable String id) {
        keycloakService.deleteClient(id);
    }
}
