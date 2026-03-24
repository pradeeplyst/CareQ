package com.careq.api.service.phonecall;

import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.careq.api.config.videoconference.VideoConferenceApiConfig;
import com.careq.api.service.videoconference.VideoConferenceAuthService;

@Service
public class PhoneCallService {

    private final VideoConferenceApiConfig videoConferenceApiConfig;
    private final VideoConferenceAuthService videoConferenceAuthService;
    private final RestTemplate restTemplate;

    @Autowired
    public PhoneCallService(VideoConferenceApiConfig videoConferenceApiConfig,
            VideoConferenceAuthService videoConferenceAuthService) {
        this.videoConferenceApiConfig = videoConferenceApiConfig;
        this.videoConferenceAuthService = videoConferenceAuthService;
        this.restTemplate = new RestTemplate();
    }

    public Map<String, Object> getUserProfile(String userId) {
        // Use the same base URL as VideoConference (usually https://api.zoom.us/v2)
        // Endpoint: /phone/users/{userId}
        String url = videoConferenceApiConfig.getBaseUrl() + "/phone/users/" + userId;
        HttpHeaders headers = getHeaders();
        HttpEntity<Void> request = new HttpEntity<>(Objects.requireNonNull(headers));

        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    Objects.requireNonNull(url),
                    Objects.requireNonNull(HttpMethod.GET),
                    Objects.requireNonNull(request),
                    new ParameterizedTypeReference<Map<String, Object>>() {
                    });
            return response.getBody();
        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to fetch Zoom Phone profile for user: " + userId + ". Error: " + e.getMessage());
        }
    }

    private HttpHeaders getHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String token = videoConferenceAuthService.getAccessToken();
        if (token == null) {
            throw new RuntimeException("Failed to obtain Zoom access token");
        }
        headers.setBearerAuth(token);
        return headers;
    }
}
