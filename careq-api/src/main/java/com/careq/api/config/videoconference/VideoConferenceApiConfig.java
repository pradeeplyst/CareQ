package com.careq.api.config.videoconference;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class VideoConferenceApiConfig {
    @Value("${videoconference.api.base-url:https://api.zoom.us/v2}")
    private String baseUrl;

    @Value("${videoconference.api.oauth.client-id}")
    private String clientId;

    @Value("${videoconference.api.oauth.client-secret}")
    private String clientSecret;

    @Value("${videoconference.api.oauth.account-id}")
    private String accountId;

    @Value("${videoconference.api.oauth.token-url:https://zoom.us/oauth/token}")
    private String tokenUrl;

    @Value("${videoconference.sdk.key:YOUR_ZOOM_SDK_KEY}")
    private String sdkKey;

    @Value("${videoconference.sdk.secret:YOUR_ZOOM_SDK_SECRET}")
    private String sdkSecret;

    @Value("${videoconference.api.zoom.default-user-id:me}")
    private String defaultUserId;

    public String getBaseUrl() {
        return baseUrl;
    }

    public String getClientId() {
        return clientId;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getTokenUrl() {
        return tokenUrl;
    }

    public String getSdkKey() {
        return sdkKey;
    }

    public String getSdkSecret() {
        return this.sdkSecret;
    }

    @Value("${videoconference.webhook.secret-token}")
    private String webhookSecretToken;

    public String getWebhookSecretToken() {
        return webhookSecretToken;
    }

    public String getDefaultUserId() {
        return defaultUserId;
    }
}
