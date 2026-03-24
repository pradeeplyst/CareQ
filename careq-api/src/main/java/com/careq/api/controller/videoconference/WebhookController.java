package com.careq.api.controller.videoconference;

import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.careq.api.config.videoconference.VideoConferenceApiConfig;
import com.careq.api.service.videoconference.VideoConferenceService;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/videoconference/webhook")
@Slf4j
public class WebhookController {

    private final VideoConferenceService videoConferenceService;
    private final VideoConferenceApiConfig videoConferenceApiConfig;

    @Autowired
    public WebhookController(VideoConferenceService videoConferenceService,
            VideoConferenceApiConfig videoConferenceApiConfig) {
        this.videoConferenceService = videoConferenceService;
        this.videoConferenceApiConfig = videoConferenceApiConfig;
    }

    @PostMapping
    public ResponseEntity<?> handleWebhook(@RequestBody Map<String, Object> payload,
            @RequestHeader(value = "x-zm-signature", required = false) String signature,
            @RequestHeader(value = "x-zm-request-timestamp", required = false) String timestamp) {

        log.info("🔔 Webhook received!");

        // 1. Validation (URL Validation Challenge)
        if ("endpoint.url_validation".equals(payload.get("event"))) {
            log.info("🔐 Handling URL Validation Challenge");
            return handleUrlValidation(payload);
        }

        // 2. Security Check (Optional but recommended for production)
        // verifySignature(signature, timestamp, payload);

        // 3. Process Events
        String event = (String) payload.get("event");
        log.info("📨 Processing Event: {}", event);

        try {
            switch (event) {
                case "meeting.started":
                    videoConferenceService.handleMeetingStarted(payload);
                    break;
                case "meeting.ended":
                    videoConferenceService.handleMeetingEnded(payload);
                    break;
                case "recording.completed":
                    videoConferenceService.handleRecordingCompleted(payload);
                    break;
                default:
                    log.info("ℹ️ Ignoring event: {}", event);
            }
        } catch (Exception e) {
            log.error("❌ Error processing webhook event {}: {}", event, e.getMessage());
        }

        return ResponseEntity.ok().build();
    }

    @SuppressWarnings("unchecked")
    private ResponseEntity<?> handleUrlValidation(Map<String, Object> payload) {
        try {
            Map<String, Object> pathPayload = (Map<String, Object>) payload.get("payload");
            String plainToken = (String) pathPayload.get("plainToken");
            String secretToken = videoConferenceApiConfig.getWebhookSecretToken();

            // Hash the plainToken using HMAC-SHA-256
            Mac hasher = Mac.getInstance("HmacSHA256");
            hasher.init(new SecretKeySpec(secretToken.getBytes(), "HmacSHA256"));
            byte[] hash = hasher.doFinal(plainToken.getBytes());

            // Convert to Hex
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1)
                    hexString.append('0');
                hexString.append(hex);
            }
            String encryptedToken = hexString.toString();

            return ResponseEntity.ok(Map.of("plainToken", plainToken, "encryptedToken", encryptedToken));
        } catch (Exception e) {
            log.error("❌ Validation failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
