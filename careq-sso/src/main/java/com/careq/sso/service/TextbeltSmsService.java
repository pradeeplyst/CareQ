package com.careq.sso.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * Textbelt SMS service implementation (free tier: 1 SMS per day per number)
 * Activated when sms.provider=textbelt
 */
@Service
@Slf4j
@ConditionalOnProperty(name = "sms.provider", havingValue = "textbelt")
public class TextbeltSmsService implements SmsService {

    @Value("${sms.textbelt.api-url:https://textbelt.com/text}")
    private String apiUrl;

    @Value("${sms.textbelt.api-key:textbelt}")
    private String apiKey;

    private final RestTemplate restTemplate;

    public TextbeltSmsService() {
        this.restTemplate = new RestTemplate();
        log.info("Textbelt SMS Service initialized (Free tier: 1 SMS/day per number)");
    }

    @Override
    @SuppressWarnings("unchecked")
    public void sendSms(String phoneNumber, String message) {
        try {
            Map<String, String> request = new HashMap<>();
            request.put("phone", phoneNumber);
            request.put("message", message);
            request.put("key", apiKey);

            ResponseEntity<Map<String, Object>> response = restTemplate.postForEntity(
                    java.util.Objects.requireNonNull(apiUrl),
                    request,
                    (Class<Map<String, Object>>) (Class<?>) Map.class);

            Map<String, Object> body = response.getBody();
            if (body != null && Boolean.FALSE.equals(body.get("success"))) {
                log.warn("Textbelt SMS failed (quota exceeded?): {}", body);
                throw new RuntimeException("Textbelt quota exceeded or error: " + body);
            }

            log.info("SMS sent via Textbelt to {}", phoneNumber);
        } catch (Exception e) {
            log.error("Failed to send SMS via Textbelt to {}", phoneNumber, e);
            throw new RuntimeException("Failed to send SMS via Textbelt", e);
        }
    }
}
