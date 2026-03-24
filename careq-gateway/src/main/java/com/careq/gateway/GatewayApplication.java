package com.careq.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * CareQ API Gateway Application
 *
 * This gateway handles:
 * - Routing requests to backend services
 * - Proxying Keycloak token endpoint (/api/v1/token)
 * - JWT token validation via Keycloak
 * - CORS configuration for frontend
 * - Rate limiting and circuit breaking
 * - Request/response logging
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
