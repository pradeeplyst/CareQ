package com.careq.api.controller.videoconference;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.careq.api.config.videoconference.VideoConferenceApiConfig;
import com.careq.api.service.videoconference.VideoConferenceService;

import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/videoconference")
@Slf4j
public class VideoConferenceController {
    private final VideoConferenceService videoConferenceService;
    private final VideoConferenceApiConfig videoConferenceApiConfig;

    @Autowired
    public VideoConferenceController(VideoConferenceService videoConferenceService,
            VideoConferenceApiConfig videoConferenceApiConfig) {
        this.videoConferenceService = videoConferenceService;
        this.videoConferenceApiConfig = videoConferenceApiConfig;
    }

    @PostMapping("/meetings/{userId}")
    public ResponseEntity<?> createMeeting(@PathVariable String userId,
            @RequestBody Map<String, Object> meetingDetails) {
        return ResponseEntity.ok(videoConferenceService.createMeeting(userId, meetingDetails));
    }

    @GetMapping("/meetings/{meetingId}")
    public ResponseEntity<?> getMeeting(@PathVariable String meetingId,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "upcoming") String type) {
        return ResponseEntity.ok(videoConferenceService.getMeeting(meetingId, type));
    }

    @GetMapping("/meetings/{meetingId}/composite-details")
    public ResponseEntity<?> getMeetingCompositeDetails(@PathVariable String meetingId) {
        return ResponseEntity.ok(videoConferenceService.getMeetingCompositeDetails(meetingId));
    }

    @DeleteMapping("/meetings/{meetingId}")
    public ResponseEntity<?> deleteMeeting(@PathVariable String meetingId) {
        videoConferenceService.deleteMeeting(meetingId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/meetings/{meetingId}/end")
    public ResponseEntity<?> endMeeting(@PathVariable String meetingId) {
        return ResponseEntity.ok(videoConferenceService.endMeeting(meetingId));
    }

    @PutMapping("/meetings/{meetingId}/chart-review")
    public ResponseEntity<?> updateChartReviewStatus(@PathVariable String meetingId,
            @RequestBody Map<String, String> payload) {
        String status = payload.get("status");
        if (status == null || (!status.equals("PENDING") && !status.equals("COMPLETED"))) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid status. Must be PENDING or COMPLETED"));
        }
        return ResponseEntity.ok(videoConferenceService.updateChartReviewStatus(meetingId, status));
    }

    @PostMapping("/meetings/signature")
    public ResponseEntity<?> generateSignature(@RequestBody Map<String, Object> request) {
        String meetingNumber = request.get("meetingNumber").toString();
        Integer role = (Integer) request.getOrDefault("role", 0);

        String signature = videoConferenceService.generateSignature(meetingNumber, role);

        Map<String, Object> response = new HashMap<>();
        response.put("signature", signature);
        response.put("sdkKey", videoConferenceApiConfig.getSdkKey());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/meetings/{meetingId}/join-url")
    public ResponseEntity<?> getJoinUrl(@PathVariable String meetingId) {
        try {
            String joinUrl = videoConferenceService.generateJoinUrl(meetingId, "User");

            Map<String, Object> response = new HashMap<>();
            response.put("joinUrl", joinUrl);
            response.put("meetingId", meetingId);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(400).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/meetings/{meetingId}/details")
    public ResponseEntity<?> getMeetingDetails(@PathVariable String meetingId) {
        try {
            Map<String, Object> meetingData = videoConferenceService.getMeetingDetails(meetingId);

            // Extract components from Zoom API response
            String joinUrl = (String) meetingData.get("join_url");
            String password = (String) meetingData.get("encrypted_password");

            if (password == null) {
                password = "";
            }

            log.info("📋 Meeting Details:");
            log.info("   ID: {}", meetingId);
            log.info("   Join URL: {}", joinUrl);
            log.info("   Password: {}", password);

            // Build web client join URL
            String webJoinUrl = joinUrl.replace("/j/", "/wc/join/");

            Map<String, Object> response = new HashMap<>();
            response.put("joinUrl", webJoinUrl);
            response.put("password", password);
            response.put("meetingId", meetingId);
            response.put("startUrl", (String) meetingData.get("start_url"));

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(400).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/meetings/{meetingId}/status")
    public ResponseEntity<?> checkMeetingStatus(@PathVariable String meetingId) {
        try {
            Map<String, Object> status = videoConferenceService.checkMeetingStatus(meetingId);

            Map<String, Object> response = new HashMap<>();
            response.put("meetingId", meetingId);
            response.put("state", status.getOrDefault("state", "unknown"));
            response.put("host_id", status.getOrDefault("host_id", ""));
            response.put("type", status.getOrDefault("type", ""));

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(400).body(Map.of("error", e.getMessage()));
        }
    }

    // --- Add this endpoint ---
    // --- Add this endpoint ---
    @PostMapping("/zoom/host-join-data/{meetingId}")
    public ResponseEntity<?> getHostJoinData(@PathVariable String meetingId, @RequestBody Map<String, Object> payload) {
        try {
            Map<String, Object> data = videoConferenceService.getHostJoinData(meetingId, payload);
            return ResponseEntity.ok(data);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(403).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(400).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/zoom/participant-join-data/{meetingId}")
    public ResponseEntity<?> getParticipantJoinData(@PathVariable String meetingId,
            @RequestBody Map<String, Object> payload) {
        try {
            Map<String, Object> data = videoConferenceService.getParticipantJoinData(meetingId, payload);
            return ResponseEntity.ok(data);
        } catch (Exception e) {
            return ResponseEntity.status(400).body(Map.of("error", e.getMessage()));
        }
    }
}
