package com.careq.sso.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.*;
import java.util.stream.Collectors;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@Profile("!gateway") // Only load when NOT in gateway mode
public class SecurityConfig {

        @Value("${app.cors.allowed-origins:http://localhost:3000,http://localhost:5173,http://localhost:5174,http://localhost:8080}")
        private String allowedOrigins;

        @Value("${app.cors.allowed-methods:GET,POST,PUT,DELETE,OPTIONS}")
        private String allowedMethods;

        @Value("${app.cors.allowed-headers:*}")
        private String allowedHeaders;

        @Value("${app.cors.allow-credentials:true}")
        private boolean allowCredentials;

        @Value("${keycloak.client-id:careq-alberta}")
        private String keycloakClientId;

        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                http
                                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                                .csrf(csrf -> csrf.disable())
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(auth -> auth
                                                // Public endpoints (no authentication required)
                                                .requestMatchers("/api/public/**").permitAll()
                                                .requestMatchers("/api/auth/**").permitAll()

                                                // Admin endpoints
                                                .requestMatchers("/api/admin/**").hasAuthority("ROLE_ADMIN")

                                                // Doctor endpoints
                                                .requestMatchers("/api/doctor/**").hasAuthority("ROLE_DOCTOR")

                                                // Patient endpoints
                                                .requestMatchers("/api/patient/**").hasAuthority("ROLE_PATIENT")

                                                // All other requests require authentication
                                                .anyRequest().authenticated())
                                .oauth2ResourceServer(oauth2 -> oauth2
                                                .jwt(jwt -> jwt
                                                                .jwtAuthenticationConverter(
                                                                                jwtAuthenticationConverter())));

                return http.build();
        }

        @Bean
        @SuppressWarnings("unchecked")
        public JwtAuthenticationConverter jwtAuthenticationConverter() {
                JwtAuthenticationConverter jwtAuthenticationConverter = new JwtAuthenticationConverter();
                jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(jwt -> {
                        Set<String> allRoles = new HashSet<>();

                        // 1. Extract Realm Roles
                        Map<String, Object> realmAccess = jwt.getClaim("realm_access");
                        if (realmAccess != null && realmAccess.get("roles") instanceof Collection) {
                                allRoles.addAll(((Collection<String>) realmAccess.get("roles")));
                        }

                        // 2. Extract Client Roles
                        Map<String, Object> resourceAccess = jwt.getClaim("resource_access");
                        if (resourceAccess != null && resourceAccess.get(keycloakClientId) instanceof Map) {
                                Map<String, Object> clientAccess = (Map<String, Object>) resourceAccess
                                                .get(keycloakClientId);
                                if (clientAccess.get("roles") instanceof Collection) {
                                        allRoles.addAll(((Collection<String>) clientAccess.get("roles")));
                                }
                        }

                        return allRoles.stream()
                                        .map(role -> new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()))
                                        .collect(Collectors.toList());
                });
                return jwtAuthenticationConverter;
        }

        @Bean
        public CorsConfigurationSource corsConfigurationSource() {
                CorsConfiguration configuration = new CorsConfiguration();
                configuration.setAllowedOrigins(Arrays.asList(allowedOrigins.split(",")));
                configuration.setAllowedMethods(Arrays.asList(allowedMethods.split(",")));
                configuration.setAllowedHeaders(Arrays.asList(allowedHeaders.split(",")));
                configuration.setAllowCredentials(allowCredentials);

                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/**", configuration);
                return source;
        }
}
