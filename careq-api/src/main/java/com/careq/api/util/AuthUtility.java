package com.careq.api.util;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import lombok.Data;
import lombok.AllArgsConstructor;
import java.util.UUID;

public class AuthUtility {

    @Data
    @AllArgsConstructor
    public static class UserData {
        private UUID userId;
        private String email;
        private java.util.List<String> roles;
    }

    public static UserData getUserData() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication != null && authentication.getPrincipal() instanceof Jwt) {
            Jwt jwt = (Jwt) authentication.getPrincipal();

            // Extract User UUID (standard 'sub' claim) and Email
            String userIdStr = jwt.getClaimAsString("sub");
            String email = jwt.getClaimAsString("email");

            // Extract Roles from Authority
            java.util.List<String> roles = authentication.getAuthorities().stream()
                    .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                    .collect(java.util.stream.Collectors.toList());

            try {
                UUID userId = userIdStr != null ? UUID.fromString(userIdStr) : null;
                return new UserData(userId, email, roles);
            } catch (IllegalArgumentException e) {
                // Return UserData with null ID if format is invalid
                return new UserData(null, email, roles);
            }
        }
        // Return empty UserData if no authentication found
        return new UserData(null, null, java.util.Collections.emptyList());
    }
}
