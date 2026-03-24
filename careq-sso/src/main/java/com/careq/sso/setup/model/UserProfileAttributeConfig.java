package com.careq.sso.setup.model;

import lombok.Data;
import java.util.Map;

@Data
public class UserProfileAttributeConfig {
    private String name;
    private String displayName;
    private Map<String, Map<String, Object>> validations;
    private Map<String, Object> annotations;
    private UserProfilePermissionsConfig permissions;
    private String selector;
    private String group;
}
