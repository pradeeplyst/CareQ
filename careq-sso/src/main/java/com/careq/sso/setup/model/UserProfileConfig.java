package com.careq.sso.setup.model;

import lombok.Data;
import java.util.List;

@Data
public class UserProfileConfig {
    private List<UserProfileAttributeConfig> attributes;
}
