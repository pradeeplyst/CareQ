package com.careq.sso.controller;

import com.careq.sso.dto.*;
import com.careq.sso.service.UserManagementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/user-management")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class AdminUserManagementController {

        private final UserManagementService userManagementService;

        /**
         * Create new user (Admin or Clinical Person)
         */
        @PostMapping("/users")
        public ResponseEntity<UserResponse> createUser(
                        @RequestBody CreateUserRequest request,
                        Authentication authentication) {

                log.info("Creating new user: {}", request.getEmail());

                // Get organization from JWT token or request body
                Jwt jwt = (Jwt) authentication.getPrincipal();
                String orgId = jwt.getClaimAsString("organization_id");
                String orgName = jwt.getClaimAsString("organization_name");

                log.debug("Found orgId in token: {}, orgName: {}", orgId, orgName);

                // Fallback to request if not in token (for Super Admins)
                if ((orgId == null || orgId.trim().isEmpty()) && request.getOrganizationId() != null) {
                        orgId = request.getOrganizationId().toString();
                        orgName = request.getOrganizationName();
                        log.info("Using fallback orgId from request: {}", orgId);
                }

                if (orgId == null || orgId.trim().isEmpty()) {
                        log.error("Organization ID is missing for user creation: {}", request.getEmail());
                        throw new RuntimeException("Organization ID is required to create a user");
                }

                try {
                        // Delegate to service (handles transaction and rollback)
                        UserResponse response = userManagementService.createUser(
                                        request,
                                        UUID.fromString(orgId),
                                        orgName);

                        log.info("User created successfully: {}", response.getId());
                        return ResponseEntity.ok(response);
                } catch (Exception e) {
                        log.error("Unexpected error during user creation: {}", e.getMessage(), e);
                        throw e; // Re-throw to be caught by GlobalExceptionHandler or return 500
                }
        }

        /**
         * Get all users
         */
        @GetMapping("/users")
        public ResponseEntity<List<UserResponse>> getAllUsers() {
                List<UserResponse> responses = userManagementService.getAllUsers();
                return ResponseEntity.ok(responses);
        }

        /**
         * Get user by ID
         */
        @GetMapping("/users/{userId}")
        public ResponseEntity<UserResponse> getUser(@PathVariable @lombok.NonNull UUID userId) {
                UserResponse response = userManagementService.getUserById(userId);
                return ResponseEntity.ok(response);
        }

        /**
         * Update user
         */
        @PutMapping("/users/{userId}")
        public ResponseEntity<UserResponse> updateUser(
                        @PathVariable @lombok.NonNull UUID userId,
                        @RequestBody UpdateUserRequest request) {

                log.info("Updating user: {}", userId);

                // Delegate to service (handles transaction and rollback)
                UserResponse response = userManagementService.updateUser(userId, request);

                log.info("User updated successfully: {}", userId);

                return ResponseEntity.ok(response);
        }

        /**
         * Delete user (soft delete in DB, hard delete in Keycloak)
         */
        @DeleteMapping("/users/{userId}")
        public ResponseEntity<Void> deleteUser(@PathVariable @lombok.NonNull UUID userId) {

                log.info("Deleting user: {}", userId);

                // Delegate to service (handles transaction and rollback)
                userManagementService.deleteUser(userId);

                log.info("User deleted successfully: {}", userId);

                return ResponseEntity.noContent().build();
        }

        /**
         * Reset user password (generates temporary password and sends via email/SMS)
         */
        @PostMapping("/users/{userId}/reset-password")
        public ResponseEntity<String> resetPassword(@PathVariable @lombok.NonNull UUID userId) {

                log.info("Resetting password for user: {}", userId);

                // Delegate to service
                userManagementService.resetPassword(userId);

                log.info("Password reset successfully for user: {}", userId);

                return ResponseEntity.ok("Password reset successfully. Temporary password sent via email/SMS.");
        }
}
