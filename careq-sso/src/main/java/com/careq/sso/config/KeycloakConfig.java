package com.careq.sso.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.ext.ContextResolver;
import org.jboss.resteasy.client.jaxrs.ResteasyClient;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.ws.rs.client.ClientBuilder;

@Configuration
public class KeycloakConfig {

    @Value("${keycloak.auth-server-url}")
    private String serverUrl;

    @Value("${keycloak.realm}")
    private String realm;

    @Value("${keycloak.client-id}")
    private String clientId;

    @Value("${keycloak.client-secret}")
    private String clientSecret;

    @Value("${keycloak.admin.username}")
    private String adminUsername;

    @Value("${keycloak.admin.password}")
    private String adminPassword;

    /**
     * Keycloak client for application use (client credentials).
     */
    @Bean
    public Keycloak keycloak() {
        return KeycloakBuilder.builder()
                .serverUrl(serverUrl)
                .realm(realm)
                .grantType("client_credentials")
                .clientId(clientId)
                .clientSecret(clientSecret)
                .build();
    }

    /**
     * Admin-authenticated Keycloak client used for setup operations.
     *
     * We register a ContextResolver<ObjectMapper> on the underlying Resteasy client.
     * ResteasyJackson2Provider.locateMapper() checks for a ContextResolver<ObjectMapper>
     * first, and will use ours (with FAIL_ON_UNKNOWN_PROPERTIES disabled) instead of
     * creating a default ObjectMapper. This gracefully handles fields like
     * "bruteForceStrategy" added in newer Keycloak server versions.
     */
    @Bean
    public Keycloak keycloakAdmin() {
        ObjectMapper tolerantMapper = new ObjectMapper()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

        ContextResolver<ObjectMapper> mapperResolver = new ContextResolver<>() {
            @Override
            public ObjectMapper getContext(Class<?> type) {
                return tolerantMapper;
            }
        };

        ResteasyClient resteasyClient = (ResteasyClient) ClientBuilder.newBuilder()
                .register(mapperResolver)
                .build();

        return KeycloakBuilder.builder()
                .serverUrl(serverUrl)
                .realm("master")
                .grantType("password")
                .clientId("admin-cli")
                .username(adminUsername)
                .password(adminPassword)
                .resteasyClient(resteasyClient)
                .build();
    }
}
