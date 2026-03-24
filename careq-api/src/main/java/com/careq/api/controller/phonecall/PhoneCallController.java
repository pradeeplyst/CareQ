package com.careq.api.controller.phonecall;

import java.util.HashMap;

import java.util.Map;

import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/phonecall")
@Slf4j
public class PhoneCallController {

    @PostMapping("/dial")
    public ResponseEntity<?> dial(@RequestBody Map<String, String> payload) {
        String targetNumber = payload.get("targetNumber");

        if (targetNumber == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "targetNumber is required"));
        }

        try {
            // Construct URI
            // Format: zoomphonecall://{number}
            String uri = "zoomphonecall://" + targetNumber;

            log.info("📞 Initiating call to: {}", targetNumber);

            // Return URL to Frontend
            Map<String, String> response = new HashMap<>();
            response.put("action", "open_url");
            response.put("url", uri);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }
}
