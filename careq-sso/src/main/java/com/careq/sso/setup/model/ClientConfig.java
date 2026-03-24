package com.careq.sso.setup.model;

import lombok.Data;
import java.util.List;
import java.util.Map;

/**
 * Client configuration settings.
 */
@Data
public class ClientConfig {
    private String clientId;
    private String secret;
    private Boolean enabled;
    private Boolean publicClient;
    private Boolean serviceAccountsEnabled;
    private Boolean directAccessGrantsEnabled;
    private List<String> redirectUris;
    private List<String> webOrigins;
    private Boolean standardFlowEnabled;
    private Boolean implicitFlowEnabled;
    private Boolean authorizationServicesEnabled;
    private Boolean fullScopeAllowed;
    private String protocol;
    private Map<String, String> attributes;
}
