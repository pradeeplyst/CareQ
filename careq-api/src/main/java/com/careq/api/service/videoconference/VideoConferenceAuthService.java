package com.careq.api.service.videoconference;

import java.util.Base64;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import java.util.Objects;
import com.careq.api.config.videoconference.VideoConferenceApiConfig;

@Service
public class VideoConferenceAuthService {

    private final VideoConferenceApiConfig videoConferenceApiConfig;
    private final RestTemplate restTemplate;

    @Autowired
    public VideoConferenceAuthService(VideoConferenceApiConfig videoConferenceApiConfig) {
        this.videoConferenceApiConfig = videoConferenceApiConfig;
        this.restTemplate = new RestTemplate();
    }

    public String getAccessToken() {
        String url = videoConferenceApiConfig.getTokenUrl();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        String auth = videoConferenceApiConfig.getClientId() + ":" + videoConferenceApiConfig.getClientSecret();
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes());
        headers.set("Authorization", "Basic " + encodedAuth);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "account_credentials");
        body.add("account_id", videoConferenceApiConfig.getAccountId());

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    Objects.requireNonNull(url),
                    Objects.requireNonNull(HttpMethod.POST),
                    request,
                    new ParameterizedTypeReference<Map<String, Object>>() {
                    });
            Map<String, Object> responseBody = response.getBody();
            if (responseBody != null && responseBody.containsKey("access_token")) {
                return (String) responseBody.get("access_token");
            }
        } catch (Exception e) {
            e.printStackTrace();
            // In a real application, you might want to throw a custom exception here
        }
        throw new RuntimeException("Failed to obtain Zoom access token");
    }
}
