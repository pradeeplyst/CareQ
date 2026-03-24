package com.careq.sso.setup.model;

import lombok.Data;
import java.util.List;
import java.util.Map;

/**
 * Role configuration settings.
 */
@Data
public class RoleConfig {
    private List<String> realm;
    private Map<String, List<String>> client;
    private Map<String, List<String>> serviceAccountRoles;
}
