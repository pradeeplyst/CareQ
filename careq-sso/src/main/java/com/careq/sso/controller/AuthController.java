package com.careq.sso.controller;

import com.careq.sso.dto.UpdateUserRequest;
import com.careq.sso.dto.UserResponse;
import com.careq.sso.service.UserManagementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/auth/users")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final UserManagementService userManagementService;

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        String sub = jwt.getSubject(); // Sub is the Keycloak UUID

        try {
            UserResponse userResponse = userManagementService.getUserById(UUID.fromString(sub));
            
            if (userResponse.isRequirePasswordUpdate()) {
                log.info("User {} requires password update. Blocking profile access.", sub);
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of(
                            "code", "FORCE_UPDATE_PASSWORD",
                            "message", "Password update required before profile access",
                            "email", userResponse.getEmail()
                        ));
            }
            
            return ResponseEntity.ok(userResponse);
        } catch (Exception e) {
            log.warn("User not found in business DB for sub: {}. Attempting email lookup.", sub);
            // Fallback to email search if ID lookup fails (optional, depends on sync strategy)
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/set-initial-password")
    public ResponseEntity<?> setInitialPassword(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody Map<String, String> request) {

        String email = jwt.getClaimAsString("email");
        String newPassword = request.get("newPassword");

        if (newPassword == null || newPassword.length() < 10) {
            return ResponseEntity.badRequest().body("Password must be at least 10 characters long");
        }

        try {
            userManagementService.completeFirstLoginPasswordSetup(email, newPassword);
            return ResponseEntity.ok(Map.of("message", "Password set successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(e.getMessage());
        }
    }

    @PutMapping("/{userId}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable @lombok.NonNull UUID userId,
            @RequestBody UpdateUserRequest request) {
        
        log.info("Self-update request for user: {}", userId);
        UserResponse response = userManagementService.updateUser(userId, request);
        return ResponseEntity.ok(response);
    }
}
