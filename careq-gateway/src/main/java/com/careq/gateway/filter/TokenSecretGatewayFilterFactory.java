package com.careq.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.factory.rewrite.ModifyRequestBodyGatewayFilterFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import reactor.core.publisher.Mono;

/**
 * Filter to automatically inject Keycloak client credentials into token
 * requests.
 * This allows the Frontend to login without knowing the client_secret.
 */
@Component
@Slf4j
public class TokenSecretGatewayFilterFactory
        extends AbstractGatewayFilterFactory<TokenSecretGatewayFilterFactory.Config> {

    @Value("${keycloak.client-id}")
    private String clientId;

    @Value("${keycloak.client-secret}")
    private String clientSecret;

    private final ModifyRequestBodyGatewayFilterFactory modifyRequestBodyFilterFactory;

    public TokenSecretGatewayFilterFactory(ModifyRequestBodyGatewayFilterFactory modifyRequestBodyFilterFactory) {
        super(Config.class);
        this.modifyRequestBodyFilterFactory = modifyRequestBodyFilterFactory;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return modifyRequestBodyFilterFactory.apply(c -> c
                .setInClass(MultiValueMap.class)
                .setOutClass(MultiValueMap.class)
                .setRewriteFunction(MultiValueMap.class, MultiValueMap.class, (exchange, body) -> {
                    log.info("Intercepting token request to inject client credentials");

                    @SuppressWarnings("unchecked")
                    MultiValueMap<String, String> formData = (MultiValueMap<String, String>) body;

                    // If body is null, create a new map
                    if (formData == null) {
                        formData = new LinkedMultiValueMap<>();
                    } else {
                        // Create a clone to avoid modifying a potentially read-only map
                        formData = new LinkedMultiValueMap<>(formData);
                    }

                    if (clientId != null) {
                        formData.set("client_id", clientId);
                    }
                    if (clientSecret != null) {
                        formData.set("client_secret", clientSecret);
                    }

                    log.debug("Successfully injected credentials into form data. Count: {}", formData.size());
                    return Mono.just(formData);
                }));
    }

    public static class Config {
        // No configuration needed for this specific filter
    }
}
