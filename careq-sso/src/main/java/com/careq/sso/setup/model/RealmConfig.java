package com.careq.sso.setup.model;

import lombok.Data;

/**
 * Realm configuration settings.
 */
@Data
public class RealmConfig {
    private String realm;
    private Boolean enabled;
    private String displayName;
    private String displayNameHtml;
    private Boolean registrationAllowed;
    private Boolean registrationEmailAsUsername;
    private Boolean rememberMe;
    private Boolean verifyEmail;
    private Boolean loginWithEmailAllowed;
    private Boolean duplicateEmailsAllowed;
    private Boolean resetPasswordAllowed;
    private Boolean editUsernameAllowed;
    private Boolean bruteForceProtected;
    private Boolean permanentLockout;
    private Integer maxFailureWaitSeconds;
    private Integer minimumQuickLoginWaitSeconds;
    private Integer waitIncrementSeconds;
    private Long quickLoginCheckMilliSeconds;
    private Integer maxDeltaTimeSeconds;
    private Integer failureFactor;
    private Integer accessTokenLifespan;
    private Integer ssoSessionIdleTimeout;
    private Integer ssoSessionMaxLifespan;
    private Integer offlineSessionIdleTimeout;
    private Integer accessCodeLifespan;
    private Integer accessCodeLifespanUserAction;
    private Integer accessCodeLifespanLogin;
    private String passwordPolicy;
    private UserProfileConfig userProfile;
}
