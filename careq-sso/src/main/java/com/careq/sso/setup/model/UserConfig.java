package com.careq.sso.setup.model;

import lombok.Data;
import java.util.Map;
import java.util.List;

/**
 * User configuration for initial user creation.
 */
@Data
public class UserConfig {
    private String username;
    private String email;
    private String firstName;
    private String lastName;
    private Boolean enabled;
    private Boolean emailVerified;
    private String password;
    private Boolean temporary;
    private List<String> realmRoles;
    private Map<String, List<String>> clientRoles;
    private Map<String, List<String>> attributes;
}
