package com.careq.sso.setup.model;

import lombok.Data;
import java.util.Set;

@Data
public class UserProfilePermissionsConfig {
    private Set<String> view;
    private Set<String> edit;
}
