package com.careq.api.service.videoconference;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import com.careq.api.model.MeetingDetails;
import com.careq.api.service.email.EmailService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.core.ParameterizedTypeReference;

import com.careq.api.config.videoconference.VideoConferenceApiConfig;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class VideoConferenceService {
    private final VideoConferenceApiConfig videoConferenceApiConfig;
    private final VideoConferenceAuthService videoConferenceAuthService;
    private final RestTemplate restTemplate;
    // Repositories
    private final com.careq.api.repository.MeetingDetailsRepository meetingDetailsRepository;
    private final com.careq.api.repository.MeetingParticipantRepository meetingParticipantRepository;
    private final com.careq.api.repository.UserRepository userRepository;

    // Dependencies for Webhook processing
    private final TranscriptionService transcriptionService;
    private final EmailService emailService;
    private final SummaryService summaryService;

    @org.springframework.beans.factory.annotation.Value("${careq.frontend.url}")
    private String frontendUrl;

    @Autowired
    @org.springframework.context.annotation.Lazy
    private VideoConferenceService self;

    @Autowired
    public VideoConferenceService(VideoConferenceApiConfig videoConferenceApiConfig,
            VideoConferenceAuthService videoConferenceAuthService,
            TranscriptionService transcriptionService,
            EmailService emailService,
            SummaryService summaryService,
            com.careq.api.repository.MeetingDetailsRepository meetingDetailsRepository,
            com.careq.api.repository.MeetingParticipantRepository meetingParticipantRepository,
            com.careq.api.repository.UserRepository userRepository) {
        this.videoConferenceApiConfig = videoConferenceApiConfig;
        this.videoConferenceAuthService = videoConferenceAuthService;
        this.transcriptionService = transcriptionService;
        this.emailService = emailService;
        this.summaryService = summaryService;
        this.meetingDetailsRepository = meetingDetailsRepository;
        this.meetingParticipantRepository = meetingParticipantRepository;
        this.userRepository = userRepository;

        org.springframework.http.client.SimpleClientHttpRequestFactory factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    public Map<String, Object> createMeeting(String userId, Map<String, Object> meetingDetails) {
        log.info("🚀 createMeeting CALLED for user: {}", userId);
        try {
            // 1. Calculate Duration on Backend (Single Source of Truth)
            String reqStartTime = (String) meetingDetails.get("start_time");
            String reqEndTime = (String) meetingDetails.get("end_time");
            String reqTimezone = (String) meetingDetails.get("timezone");

            long diffMinutes = 30; // Default
            if (reqStartTime != null && reqEndTime != null && reqTimezone != null) {
                try {
                    java.time.ZoneId zoneId = java.time.ZoneId.of(reqTimezone);
                    java.time.format.DateTimeFormatter parser = java.time.format.DateTimeFormatter
                            .ofPattern("yyyy-MM-dd'T'HH:mm:ss");

                    java.time.LocalDateTime localStart = java.time.LocalDateTime.parse(reqStartTime, parser);
                    java.time.LocalDateTime localEnd = java.time.LocalDateTime.parse(reqEndTime, parser);

                    java.time.ZonedDateTime zdtStart = localStart.atZone(zoneId);
                    java.time.ZonedDateTime zdtEnd = localEnd.atZone(zoneId);

                    diffMinutes = java.time.Duration.between(zdtStart, zdtEnd).toMinutes();
                    meetingDetails.put("duration", diffMinutes);

                    log.info("📊 Calculated Duration: {} mins for meeting creation.", diffMinutes);
                } catch (Exception ex) {
                    log.error("⚠️ Failed to pre-calculate duration: {}", ex.getMessage());
                }
            }

            String targetUserId = userId;
            if (userId != null && userId.contains("@")) {
                targetUserId = videoConferenceApiConfig.getDefaultUserId();
                log.info("📧 Provided userId '{}' looks like an email. Using default Zoom userId: '{}'", userId,
                        targetUserId);
            }

            String url = videoConferenceApiConfig.getBaseUrl() + "/users/" + targetUserId + "/meetings";
            HttpHeaders headers = getHeaders();
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(meetingDetails, Objects.requireNonNull(headers));

            log.info("📤 Sending POST to Zoom: {}", url);
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    Objects.requireNonNull(url),
                    Objects.requireNonNull(HttpMethod.POST),
                    Objects.requireNonNull(request),
                    new ParameterizedTypeReference<Map<String, Object>>() {
                    });

            Map<String, Object> responseBody = response.getBody();
            if (responseBody != null) {
                try {
                    String meetingId = String.valueOf(responseBody.get("id"));
                    String uuid = (String) responseBody.get("uuid");
                    String topic = (String) responseBody.get("topic");
                    String joinUrl = (String) responseBody.get("join_url");

                    String hostEmail = (String) meetingDetails.get("notificationEmail");
                    String agenda = (String) meetingDetails.get("agenda");

                    String doctorEmail = (String) meetingDetails.get("doctorEmail");
                    String nurseEmail = (String) meetingDetails.get("nurseEmail");

                    MeetingDetails details = new MeetingDetails();
                    details.setMeetingId(meetingId);
                    details.setMeetingUuid(uuid);
                    details.setTopic(topic);
                    details.setAgenda(agenda);
                    details.setJoinUrl(joinUrl);
                    details.setHostEmail(hostEmail);
                    details.setDoctorEmail(doctorEmail);
                    details.setNurseEmail(nurseEmail);
                    details.setStatus("SCHEDULED");
                    details.setTranscriptSent(false);
                    details.setNotified(false);

                    // Set Created By from AuthUtility
                    com.careq.api.util.AuthUtility.UserData userData = com.careq.api.util.AuthUtility.getUserData();
                    details.setCreatedBy(userData.getEmail() != null ? userData.getEmail() : userId);

                    // Date Handling - Standardized UTC with 'Z'
                    details.setBookingTime(com.careq.api.util.DateUtils.getCurrentUtcFormatted());

                    if (reqStartTime != null && reqEndTime != null && reqTimezone != null) {
                        try {
                            java.time.ZoneId zoneId = java.time.ZoneId.of(reqTimezone);
                            java.time.format.DateTimeFormatter parser = java.time.format.DateTimeFormatter
                                    .ofPattern("yyyy-MM-dd'T'HH:mm:ss");

                            java.time.LocalDateTime localStart = java.time.LocalDateTime.parse(reqStartTime, parser);
                            java.time.LocalDateTime localEnd = java.time.LocalDateTime.parse(reqEndTime, parser);

                            java.time.ZonedDateTime zdtStart = localStart.atZone(zoneId);
                            java.time.ZonedDateTime zdtEnd = localEnd.atZone(zoneId);

                            java.time.LocalDateTime utcStart = zdtStart.withZoneSameInstant(java.time.ZoneId.of("UTC"))
                                    .toLocalDateTime();
                            java.time.LocalDateTime utcEnd = zdtEnd.withZoneSameInstant(java.time.ZoneId.of("UTC"))
                                    .toLocalDateTime();

                            long finalDiffMins = java.time.Duration.between(zdtStart, zdtEnd).toMinutes();

                            details.setStartTime(com.careq.api.util.DateUtils.formatUtc(utcStart));
                            details.setDuration(com.careq.api.util.DateUtils.formatDuration(finalDiffMins * 60));

                            String startFmt = com.careq.api.util.DateUtils.formatUtc(utcStart);
                            String endFmt = com.careq.api.util.DateUtils.formatUtc(utcEnd);
                            details.setScheduledTimeRange(startFmt + " - " + endFmt + " UTC");
                        } catch (Exception ex) {
                            log.error("⚠️ Error storing metadata: {}", ex.getMessage());
                        }
                    }

                    details.setCreatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                    details.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());

                    meetingDetailsRepository.save(details);
                    log.info("💾 Stored meeting details in DB: ID={}, UUID={}, Duration={}", meetingId, uuid,
                            details.getDuration());

                } catch (Exception e) {
                    log.error("⚠️ Failed to store meeting details in DB: {}", e.getMessage());
                    e.printStackTrace();
                }
            } else {
                log.warn("⚠️ Meeting Response Body is NULL");
            }

            return responseBody;
        } catch (Exception e) {
            log.error("❌ CRITICAL ERROR in createMeeting: {}", e.getMessage(), e);
            throw e;
        }
    }

    public Map<String, Object> getMeeting(String userId, String type) {
        log.info("🔍 Fetching {} meetings for user from DB: {}", type, userId);
        try {
            long start = System.currentTimeMillis();

            com.careq.api.util.AuthUtility.UserData userData = com.careq.api.util.AuthUtility.getUserData();
            String currentUserId = userData.getUserId() != null ? userData.getUserId().toString() : userId;
            String currentUserEmail = userData.getEmail() != null ? userData.getEmail() : userId;

            List<MeetingDetails> dbMeetings;
            java.time.Instant nowInstant = java.time.Instant.now();
            java.time.format.DateTimeFormatter isoFormatter = java.time.format.DateTimeFormatter
                    .ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
                    .withZone(java.time.ZoneId.of("UTC"));

            boolean isAdmin = userData.getRoles().contains("ADMIN") || userData.getRoles().contains("ROLE_ADMIN");
            boolean isDoctor = userData.getRoles().contains("DOCTOR") || userData.getRoles().contains("ROLE_DOCTOR");
            boolean isNurse = userData.getRoles().contains("NURSE") || userData.getRoles().contains("ROLE_NURSE");

            if (isAdmin) {
                dbMeetings = meetingDetailsRepository.findAll();
            } else if (isDoctor) {
                dbMeetings = meetingDetailsRepository.findByDoctorEmail(currentUserEmail);
            } else if (isNurse) {
                dbMeetings = meetingDetailsRepository.findByNurseEmail(currentUserEmail);
            } else {
                dbMeetings = meetingDetailsRepository.findByCreatedBy(currentUserEmail);
            }

            log.info("🔍 User {} filtering {} meetings for type: {}", currentUserEmail, dbMeetings.size(), type);

            List<Map<String, Object>> meetings = dbMeetings.stream().filter(m -> {
                try {
                    String status = m.getStatus();
                    if ("COMPLETED".equalsIgnoreCase(status) || "CANCELLED".equalsIgnoreCase(status)) {
                        return "past".equalsIgnoreCase(type);
                    }
                    if ("STARTED".equalsIgnoreCase(status)) {
                        return "current".equalsIgnoreCase(type);
                    }

                    String startStr = m.getStartTime();
                    if (startStr == null)
                        return false;

                    java.time.LocalDateTime startLocal = java.time.LocalDateTime.parse(startStr, isoFormatter);
                    java.time.Instant meetingStart = startLocal.atZone(java.time.ZoneId.of("UTC")).toInstant();

                    long durationSeconds = 30 * 60; // Default 30 mins
                    if (m.getDuration() != null && m.getDuration().contains(":")) {
                        String[] parts = m.getDuration().split(":");
                        if (parts.length == 3) {
                            durationSeconds = Long.parseLong(parts[0]) * 3600 +
                                    Long.parseLong(parts[1]) * 60 +
                                    Long.parseLong(parts[2]);
                        }
                    }
                    java.time.Instant meetingEnd = meetingStart.plusSeconds(durationSeconds);

                    if ("upcoming".equalsIgnoreCase(type)) {
                        return meetingStart.isAfter(nowInstant) ||
                                ("SCHEDULED".equalsIgnoreCase(m.getStatus()) && meetingEnd.isAfter(nowInstant));
                    } else if ("current".equalsIgnoreCase(type)) {
                        return (meetingStart.isBefore(nowInstant) || meetingStart.equals(nowInstant))
                                && meetingEnd.isAfter(nowInstant);
                    } else if ("past".equalsIgnoreCase(type)) {
                        return meetingEnd.isBefore(nowInstant) || meetingEnd.equals(nowInstant);
                    }
                    return false;
                } catch (Exception e) {
                    log.warn("Parsing error in meeting filter for {}: {}", m.getMeetingId(), e.getMessage());
                    return false;
                }
            }).sorted((a, b) -> {
                if ("past".equalsIgnoreCase(type)) {
                    return b.getStartTime().compareTo(a.getStartTime());
                } else {
                    return a.getStartTime().compareTo(b.getStartTime());
                }
            }).map(m -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", m.getMeetingId());
                map.put("uuid", m.getMeetingUuid());
                map.put("topic", m.getTopic());
                map.put("start_time", m.getStartTime());
                map.put("actual_start_time", m.getActualStartTime());
                map.put("actual_end_time", m.getActualEndTime());
                map.put("duration", m.getDuration());
                map.put("join_url", m.getJoinUrl());
                map.put("created_at", m.getCreatedAt());
                map.put("timezone", "UTC");
                map.put("status", m.getStatus());
                map.put("chartReviewStatus", m.getChartReviewStatus());
                map.put("doctorEmail", m.getDoctorEmail());
                map.put("nurseEmail", m.getNurseEmail());
                map.put("meetingSummary", summaryService.readSummaryFromBytes(m.getMeetingSummary()));

                String status = m.getStatus();
                if ("STARTED".equalsIgnoreCase(status)) {
                    map.put("type", 2);
                } else if ("COMPLETED".equalsIgnoreCase(status)) {
                    map.put("type", 3);
                } else {
                    map.put("type", 2);
                }

                return map;
            }).collect(Collectors.toList());

            Map<String, Object> response = new HashMap<>();
            response.put("meetings", meetings);

            log.info("✅ Fetched {} {} meetings from DB in {}ms", meetings.size(), type,
                    System.currentTimeMillis() - start);
            return response;
        } catch (Exception e) {
            log.error("❌ Error fetching meetings from DB for user {}: {}", userId, e.getMessage());
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("meetings", java.util.Collections.emptyList());
            return fallback;
        }
    }

    public Map<String, Object> getMeetingCompositeDetails(String meetingId) {
        log.info("🔍 Fetching composite details for meeting: {}", meetingId);
        try {
            List<MeetingDetails> detailsList = meetingDetailsRepository.findByMeetingId(meetingId);
            if (detailsList.isEmpty()) {
                throw new RuntimeException("Meeting not found");
            }
            MeetingDetails details = detailsList.get(0);
            String uuid = details.getMeetingUuid();

            List<com.careq.api.model.MeetingParticipant> participants = new ArrayList<>();
            if (uuid != null) {
                participants = meetingParticipantRepository.findByMeetingUuid(uuid);
            }

            Map<String, Object> response = new HashMap<>();

            // Convert byte[] to String for the frontend
            String summaryText = null;
            if (details.getMeetingSummary() != null) {
                summaryText = summaryService.readSummaryFromBytes(details.getMeetingSummary());
            }

            // We need to clone the metadata since it's a JPA entity and we want to change
            // one field for the API
            Map<String, Object> metadataMap = new HashMap<>();
            metadataMap.put("id", details.getId());
            metadataMap.put("meetingId", details.getMeetingId());
            metadataMap.put("meetingUuid", details.getMeetingUuid());
            metadataMap.put("topic", details.getTopic());
            metadataMap.put("agenda", details.getAgenda());
            metadataMap.put("startTime", details.getStartTime());
            metadataMap.put("actualStartTime", details.getActualStartTime());
            metadataMap.put("actualEndTime", details.getActualEndTime());
            metadataMap.put("duration", details.getDuration());
            metadataMap.put("status", details.getStatus());
            metadataMap.put("meetingSummary", summaryText);
            metadataMap.put("chartReviewStatus", details.getChartReviewStatus());

            response.put("metadata", metadataMap);
            response.put("participants", participants);

            return response;
        } catch (Exception e) {
            log.error("❌ Error fetching composite details: {}", e.getMessage());
            throw new RuntimeException("Failed to fetch details: " + e.getMessage());
        }
    }

    public Map<String, Object> getMeetingDetails(String meetingId) {
        String url = videoConferenceApiConfig.getBaseUrl() + "/meetings/" + meetingId;
        HttpHeaders headers = getHeaders();
        HttpEntity<Void> request = new HttpEntity<>(Objects.requireNonNull(headers));
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                Objects.requireNonNull(url),
                Objects.requireNonNull(HttpMethod.GET),
                Objects.requireNonNull(request),
                new ParameterizedTypeReference<Map<String, Object>>() {
                });
        return response.getBody();
    }

    public void deleteMeeting(String meetingId) {
        com.careq.api.util.AuthUtility.UserData userData = com.careq.api.util.AuthUtility.getUserData();

        java.util.List<MeetingDetails> meetings = meetingDetailsRepository.findByMeetingId(meetingId);
        if (meetings.isEmpty()) {
            log.warn("Meeting {} not found in local DB during delete. Proceeding to delete from Zoom.", meetingId);
        } else {
            MeetingDetails details = meetings.get(0);
            boolean isAdmin = userData.getRoles().contains("ADMIN") || userData.getRoles().contains("ROLE_ADMIN");
            boolean isOwner = details.getCreatedBy() != null && details.getCreatedBy()
                    .equals(userData.getUserId() != null ? userData.getUserId().toString() : "");

            if (!isAdmin && !isOwner) {
                log.warn("⛔ ACCESS DENIED: User {} tried to delete meeting {} owned by {}", userData.getUserId(),
                        meetingId, details.getCreatedBy());
                throw new org.springframework.security.access.AccessDeniedException(
                        "You are not authorized to delete this meeting.");
            }

            details.setStatus("CANCELLED");
            details.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
            meetingDetailsRepository.save(details);
            log.info("🗑️ Meeting {} stats set to CANCELLED by user {}", meetingId, userData.getUserId());
        }

        String url = videoConferenceApiConfig.getBaseUrl() + "/meetings/" + meetingId;
        HttpHeaders headers = getHeaders();
        HttpEntity<Void> request = new HttpEntity<>(Objects.requireNonNull(headers));
        restTemplate.exchange(
                Objects.requireNonNull(url),
                Objects.requireNonNull(HttpMethod.DELETE),
                Objects.requireNonNull(request),
                Void.class);
    }

    public Map<String, Object> endMeeting(String meetingId) {
        String url = videoConferenceApiConfig.getBaseUrl() + "/meetings/" + meetingId + "/status";
        HttpHeaders headers = getHeaders();
        Map<String, String> body = new HashMap<>();
        body.put("action", "end");
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, Objects.requireNonNull(headers));
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                Objects.requireNonNull(url),
                Objects.requireNonNull(HttpMethod.PUT),
                Objects.requireNonNull(request),
                new ParameterizedTypeReference<Map<String, Object>>() {
                });
        return response.getBody();
    }

    public Map<String, Object> updateChartReviewStatus(String meetingId, String status) {
        log.info("📝 Updating chart review status for meeting {} to {}", meetingId, status);
        try {
            List<MeetingDetails> meetings = meetingDetailsRepository.findByMeetingId(meetingId);
            if (meetings.isEmpty()) {
                throw new RuntimeException("Meeting not found: " + meetingId);
            }

            MeetingDetails details = meetings.get(0);
            details.setChartReviewStatus(status);
            details.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
            meetingDetailsRepository.save(details);

            Map<String, Object> response = new HashMap<>();
            response.put("message", "Chart review status updated successfully");
            response.put("meetingId", meetingId);
            response.put("chartReviewStatus", status);
            return response;
        } catch (Exception e) {
            log.error("❌ Failed to update chart review status for meeting {}: {}", meetingId, e.getMessage());
            throw new RuntimeException("Failed to update chart review status: " + e.getMessage());
        }
    }

    public String generateSignature(String meetingNumber, Integer role) {
        String sdkKey = videoConferenceApiConfig.getSdkKey();
        if (sdkKey == null || sdkKey.isEmpty() || sdkKey.equals("YOUR_ZOOM_SDK_KEY")) {
            throw new RuntimeException(
                    "ZOOM_SDK_KEY not configured. Set environment variable or application.properties");
        }

        try {
            long timestamp = System.currentTimeMillis() / 1000 + 60;
            String message = sdkKey + meetingNumber + timestamp + role;

            Mac hmac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKeySpec = new SecretKeySpec(
                    sdkKey.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256");
            hmac.init(secretKeySpec);

            byte[] hash = hmac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            String signature = Base64.getEncoder().encodeToString(hash);

            return signature + "." + timestamp;
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate Zoom signature: " + e.getMessage());
        }
    }

    public String generateJoinUrl(String meetingNumber, String userName) {
        try {
            Map<String, Object> meetingDetails = getMeetingDetails(meetingNumber);

            String joinUrl = (String) meetingDetails.get("join_url");
            if (joinUrl == null) {
                log.warn("⚠️ join_url not found in meeting details for {}", meetingNumber);
                return "";
            }

            String webClientUrl = joinUrl.replace("/j/", "/wc/join/");
            String finalUrl = webClientUrl + (webClientUrl.contains("?") ? "&" : "?") + "zc=0";

            log.info("🌐 Web Client URL generated: {}", finalUrl);
            return finalUrl;
        } catch (Exception e) {
            log.error("❌ Failed to generate join URL for {}: {}", meetingNumber, e.getMessage());
            return "";
        }
    }

    public Map<String, Object> checkMeetingStatus(String meetingId) {
        try {
            String url = videoConferenceApiConfig.getBaseUrl() + "/meetings/" + meetingId;
            HttpHeaders headers = getHeaders();
            HttpEntity<Void> request = new HttpEntity<>(Objects.requireNonNull(headers));
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    Objects.requireNonNull(url),
                    Objects.requireNonNull(HttpMethod.GET),
                    Objects.requireNonNull(request),
                    new ParameterizedTypeReference<Map<String, Object>>() {
                    });

            Map<String, Object> meetingData = response.getBody();
            log.info("📊 Meeting Status for {}: {}", meetingId,
                    meetingData != null ? meetingData.get("status") : "null");

            return meetingData != null ? meetingData : new HashMap<>();
        } catch (Exception e) {
            log.error("⚠️ Error checking meeting status for {}: {}", meetingId, e.getMessage());
            return new HashMap<>();
        }
    }

    public String generateSdkSignature(String meetingNumber, int role) {
        String sdkKey = videoConferenceApiConfig.getSdkKey();
        String sdkSecret = videoConferenceApiConfig.getSdkSecret();

        if (sdkKey == null || sdkKey.isEmpty() || sdkSecret == null || sdkSecret.isEmpty()) {
            throw new RuntimeException("ZOOM_SDK_KEY or ZOOM_SDK_SECRET not configured.");
        }

        sdkKey = sdkKey.trim();
        sdkSecret = sdkSecret.trim();

        try {
            long iat = (System.currentTimeMillis() / 1000) - 600;
            long exp = iat + 7200;

            log.info("🔐 Generating Minimal Zoom SDK Signature: sdkKey={}, mn={}, role={}, iat={}",
                    sdkKey, meetingNumber, role, iat);

            long mn = Long.parseLong(meetingNumber);

            return io.jsonwebtoken.Jwts.builder()
                    .claim("sdkKey", sdkKey)
                    .claim("mn", mn)
                    .claim("role", role)
                    .claim("iat", iat)
                    .claim("exp", exp)
                    .claim("tokenExp", exp)
                    .signWith(new javax.crypto.spec.SecretKeySpec(sdkSecret.getBytes(StandardCharsets.UTF_8),
                            "HmacSHA256"))
                    .compact();
        } catch (Exception e) {
            log.error("❌ Failed to generate Zoom SDK signature: {}", e.getMessage());
            throw new RuntimeException("Failed to generate SDK JWT signature: " + e.getMessage(), e);
        }
    }

    public String fetchZakToken(String userId) {
        String url = videoConferenceApiConfig.getBaseUrl() + "/users/" + userId + "/token?type=zak";
        HttpHeaders headers = getHeaders();
        HttpEntity<Void> request = new HttpEntity<>(Objects.requireNonNull(headers));
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                Objects.requireNonNull(url),
                Objects.requireNonNull(HttpMethod.GET),
                Objects.requireNonNull(request),
                new ParameterizedTypeReference<Map<String, Object>>() {
                });
        Map<String, Object> body = response.getBody();
        Object token = body != null ? body.get("token") : null;
        if (token == null)
            throw new RuntimeException("Failed to fetch ZAK token for user: " + userId);
        return token.toString();
    }

    public Map<String, Object> getParticipantJoinData(String meetingId, Map<String, Object> payload) {
        log.info("👤 Fetching participant join data for meeting: {}", meetingId);

        String displayName = (String) payload.getOrDefault("displayName", "Guest");

        Map<String, Object> meetingDetails = getMeetingDetails(meetingId);
        if (meetingDetails == null || meetingDetails.isEmpty()) {
            throw new RuntimeException("Meeting not found: " + meetingId);
        }

        String meetingNumber = meetingId;
        String passcode = "";
        if (meetingDetails.get("password") != null) {
            passcode = meetingDetails.get("password").toString();
        } else if (meetingDetails.get("encrypted_password") != null) {
            passcode = meetingDetails.get("encrypted_password").toString();
        }

        String signature = generateSdkSignature(meetingNumber, 0);
        String sdkKey = videoConferenceApiConfig.getSdkKey().trim();
        String joinUrl = generateJoinUrl(meetingNumber, displayName);

        Map<String, Object> result = new HashMap<>();
        result.put("meetingNumber", meetingNumber);
        result.put("sdkKey", sdkKey);
        result.put("signature", signature);
        result.put("userName", displayName);
        result.put("passcode", passcode);
        result.put("joinUrl", joinUrl);

        log.info("✅ Participant join data prepared for {} (User: {})", meetingId, displayName);
        return result;
    }

    public Map<String, Object> getHostJoinData(String meetingId, Map<String, Object> payload) {
        log.info("🎬 Fetching host join data for meeting: {}", meetingId);

        String displayName = (String) payload.getOrDefault("displayName", "Host");

        com.careq.api.util.AuthUtility.UserData userData = com.careq.api.util.AuthUtility.getUserData();

        java.util.List<MeetingDetails> meetings = meetingDetailsRepository.findByMeetingId(meetingId);
        String ownerId = "";
        if (!meetings.isEmpty()) {
            ownerId = meetings.get(0).getCreatedBy();
            boolean isAdmin = userData.getRoles().contains("ADMIN") || userData.getRoles().contains("ROLE_ADMIN");
            boolean isOwner = ownerId != null
                    && ownerId.equals(userData.getUserId() != null ? userData.getUserId().toString() : "");

            if (!isAdmin && !isOwner) {
                log.warn("⛔ ACCESS DENIED: User {} tried to HOST meeting {} owned by {}", userData.getUserId(),
                        meetingId, ownerId);
                throw new org.springframework.security.access.AccessDeniedException(
                        "You are not authorized to HOST this meeting.");
            }
        } else {
            log.warn("⚠️ Meeting {} not found in local DB during Host check.", meetingId);
        }

        Map<String, Object> meetingDetails = getMeetingDetails(meetingId);
        if (meetingDetails == null || meetingDetails.isEmpty()) {
            throw new RuntimeException("Meeting not found: " + meetingId);
        }

        String meetingNumber = meetingId;
        String passcode = "";
        if (meetingDetails.get("password") != null) {
            passcode = meetingDetails.get("password").toString();
        } else if (meetingDetails.get("encrypted_password") != null) {
            passcode = meetingDetails.get("encrypted_password").toString();
        }

        String hostId = meetingDetails.get("host_id") != null ? meetingDetails.get("host_id").toString() : null;
        if (hostId == null) {
            throw new RuntimeException("host_id not found in meeting details for " + meetingId);
        }

        String signature = generateSdkSignature(meetingNumber, 1);
        String sdkKey = videoConferenceApiConfig.getSdkKey().trim();
        String zak = fetchZakToken(hostId);
        String joinUrl = generateJoinUrl(meetingNumber, displayName);

        Map<String, Object> result = new HashMap<>();
        result.put("meetingNumber", meetingNumber);
        result.put("sdkKey", sdkKey);
        result.put("signature", signature);
        result.put("zak", zak);
        result.put("userName", displayName);
        result.put("passcode", passcode);
        result.put("joinUrl", joinUrl);

        log.info("✅ Host join data prepared for {} (User: {})", meetingId, displayName);
        return result;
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

    // --- Webhook Handlers ---

    public void handleMeetingStarted(Map<String, Object> payload) {
        Map<String, Object> object = (Map<String, Object>) payload.get("payload");
        Map<String, Object> meeting = (Map<String, Object>) object.get("object");
        String meetingId = String.valueOf(meeting.get("id"));
        String uuid = (String) meeting.get("uuid");
        log.info("🔔 Webhook: Meeting Started: ID={}, UUID={}", meetingId, uuid);

        try {
            java.util.Optional<MeetingDetails> optDetails = meetingDetailsRepository.findByMeetingUuid(uuid);

            if (optDetails.isPresent()) {
                MeetingDetails details = optDetails.get();
                details.setStatus("STARTED");
                details.setActualStartTime(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                details.setTranscriptSent(false);
                details.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                meetingDetailsRepository.save(details);
                log.info("🔄 Meeting {} (UUID: {}) STARTED. DB Updated.", meetingId, uuid);
            } else {
                // If UUID doesn't match, check if there's a SCHEDULED meeting with this Meeting
                // ID
                List<MeetingDetails> scheduledMeetings = meetingDetailsRepository.findByMeetingId(meetingId);
                MeetingDetails scheduledMeeting = scheduledMeetings.stream()
                        .filter(m -> "SCHEDULED".equals(m.getStatus()))
                        .findFirst()
                        .orElse(null);

                if (scheduledMeeting != null) {
                    log.info("📌 Adopting existing SCHEDULED record for Meeting ID: {} with new UUID: {}", meetingId,
                            uuid);
                    scheduledMeeting.setMeetingUuid(uuid); // Update to the actual session UUID
                    scheduledMeeting.setStatus("STARTED");
                    scheduledMeeting.setActualStartTime(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                    scheduledMeeting.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                    meetingDetailsRepository.save(scheduledMeeting);
                } else {
                    log.info("🆕 New Session detected for Meeting ID: {}. Creating partial record.", meetingId);
                    MeetingDetails newSession = new MeetingDetails();
                    newSession.setMeetingUuid(uuid);
                    newSession.setMeetingId(meetingId);
                    newSession.setStatus("STARTED");
                    newSession.setActualStartTime(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                    newSession.setCreatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                    newSession.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());

                    // Try to copy metadata from any existing record for this ID (even if not
                    // scheduled)
                    MeetingDetails parent = scheduledMeetings.isEmpty() ? null : scheduledMeetings.get(0);
                    if (parent != null) {
                        newSession.setTopic(parent.getTopic());
                        newSession.setAgenda(parent.getAgenda());
                        newSession.setHostEmail(parent.getHostEmail());
                        newSession.setCreatedBy(parent.getCreatedBy());
                        newSession.setJoinUrl(parent.getJoinUrl());
                        newSession.setStartTime(parent.getStartTime());
                        newSession.setScheduledTimeRange(parent.getScheduledTimeRange());
                        newSession.setBookingTime(parent.getBookingTime());
                        newSession.setDuration(parent.getDuration());
                    } else {
                        log.warn("⚠️ No parent meeting found for ID {}. Creating orphan session.", meetingId);
                        newSession.setTopic("Unscheduled Meeting " + meetingId);
                        newSession.setStartTime(newSession.getActualStartTime());
                    }
                    meetingDetailsRepository.save(newSession);
                }
            }
        } catch (Exception e) {
            log.error("❌ Error processing meeting.started: {}", e.getMessage());
        }
    }

    public void handleMeetingEnded(Map<String, Object> payload) {
        Map<String, Object> object = (Map<String, Object>) payload.get("payload");
        Map<String, Object> meeting = (Map<String, Object>) object.get("object");
        String meetingId = String.valueOf(meeting.get("id"));
        String uuid = (String) meeting.get("uuid");
        log.info("🔔 Webhook: Meeting Ended: ID={}, UUID={}", meetingId, uuid);

        try {
            java.util.Optional<MeetingDetails> optDetails = meetingDetailsRepository.findByMeetingUuid(uuid);
            if (optDetails.isPresent()) {
                MeetingDetails details = optDetails.get();
                details.setStatus("COMPLETED");
                details.setActualEndTime(com.careq.api.util.DateUtils.getCurrentUtcFormatted());

                if (details.getActualStartTime() != null && details.getActualEndTime() != null) {
                    try {
                        java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter
                                .ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
                                .withZone(java.time.ZoneId.of("UTC"));
                        java.time.LocalDateTime start = java.time.LocalDateTime.parse(details.getActualStartTime(),
                                formatter);
                        java.time.LocalDateTime end = java.time.LocalDateTime.parse(details.getActualEndTime(),
                                formatter);
                        long seconds = java.time.Duration.between(start, end).getSeconds();
                        details.setDuration(com.careq.api.util.DateUtils.formatDuration(seconds > 0 ? seconds : 0));
                    } catch (Exception ex) {
                        log.warn("⚠️ Failed to calculate final duration for meeting {}: {}", meetingId,
                                ex.getMessage());
                    }
                }

                details.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                meetingDetailsRepository.save(details);
                log.info("🛑 Meeting {} (UUID: {}) ENDED. Actual Duration: {}", meetingId, uuid, details.getDuration());

                scheduleParticipantFetch(meetingId, uuid, 1);

            } else {
                log.warn("⚠️ Received meeting.ended for unknown UUID: {}", uuid);
            }
        } catch (Exception e) {
            log.error("❌ Error processing meeting.ended: {}", e.getMessage());
        }
    }

    private void scheduleParticipantFetch(String meetingId, String uuid, int attempt) {
        long delay = (attempt == 1) ? 30 : (attempt == 2 ? 60 : 120);
        log.info("⏳ Scheduling participant fetch for meeting {} (Attempt {}) in {} seconds...", meetingId, attempt,
                delay);

        scheduler.schedule(() -> {
            try {
                log.info("🚀 Attempt {}/3: Fetching participants for meeting {}", attempt, meetingId);
                List<com.careq.api.model.MeetingParticipant> participants = fetchAndSaveParticipants(meetingId, uuid);

                if (participants.isEmpty() && attempt < 3) {
                    log.warn("⚠️ No participants found for meeting {} (Attempt {}). Retrying...", meetingId, attempt);
                    scheduleParticipantFetch(meetingId, uuid, attempt + 1);
                } else if (!participants.isEmpty()) {
                    log.info("✅ Successfully fetched {} participants for meeting {}.", participants.size(), meetingId);
                } else {
                    log.error("❌ GAVE UP: No participants found for meeting {} after 3 attempts.", meetingId);
                }
            } catch (Exception e) {
                log.error("❌ Error fetching participants for meeting {} (Attempt {}): {}", meetingId, attempt,
                        e.getMessage());
                if (attempt < 3) {
                    scheduleParticipantFetch(meetingId, uuid, attempt + 1);
                }
            }
        }, delay, TimeUnit.SECONDS);
    }

    public void handleRecordingCompleted(Map<String, Object> payload) {
        Map<String, Object> object = (Map<String, Object>) payload.get("payload");
        Map<String, Object> recording = (Map<String, Object>) object.get("object");
        String meetingId = String.valueOf(recording.get("id"));
        String uuid = (String) recording.get("uuid");
        log.info("🔔 Webhook: Recording Completed for Meeting: ID={}, UUID={}", meetingId, uuid);

        processTranscriptForMeeting(meetingId, uuid);
    }

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    private void processTranscriptForMeeting(String meetingId, String uuid) {
        log.info("⏳ Scheduling transcript check for meeting: {} (UUID: {}) in 1 minute...", meetingId, uuid);
        scheduler.schedule(() -> attemptTranscriptFetch(meetingId, uuid, 1), 1, TimeUnit.MINUTES);
    }

    @org.springframework.transaction.annotation.Transactional
    public void attemptTranscriptFetch(String meetingId, String uuid, int attempt) {
        try {
            log.info("🚀 Attempt {}/3: Fetching transcript for meeting: {} (UUID: {})", attempt, meetingId, uuid);

            java.util.Optional<MeetingDetails> optDetails = meetingDetailsRepository.findByMeetingUuid(uuid);

            String downloadUrl = null;
            try {
                downloadUrl = transcriptionService.getTranscriptDownloadUrl(uuid);
                if (downloadUrl == null) {
                    downloadUrl = transcriptionService.getTranscriptDownloadUrl(meetingId);
                }
            } catch (Exception e) {
                log.warn("   ⚠️ Transcript not ready yet for {} (Attempt {}): {}", meetingId, attempt, e.getMessage());
            }

            if (downloadUrl != null) {
                log.info("   ✅ Transcript found! Extracting text and summarizing via Webhook logic...");
                String cleanTranscriptText = null;
                try {
                    cleanTranscriptText = transcriptionService.getTranscriptContent(uuid);
                } catch (Exception e) {
                }

                if (cleanTranscriptText == null || cleanTranscriptText.isEmpty()) {
                    cleanTranscriptText = transcriptionService.getTranscriptContent(meetingId);
                }

                String aiSummaryString = summaryService.generateMeetingSummary(cleanTranscriptText);
                if (optDetails.isPresent() && aiSummaryString != null) {
                    MeetingDetails details = optDetails.get();
                    details.setMeetingSummary(aiSummaryString.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    details.setTranscriptSent(true);
                    details.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                    meetingDetailsRepository.save(details);
                }

                List<com.careq.api.model.MeetingParticipant> participants = self.fetchAndSaveParticipants(meetingId,
                        uuid);

                Set<String> recipientEmails = participants.stream()
                        .map(com.careq.api.model.MeetingParticipant::getUserEmail)
                        .filter(email -> email != null && !email.isEmpty())
                        .collect(Collectors.toSet());

                if (optDetails.isPresent() && optDetails.get().getHostEmail() != null
                        && !optDetails.get().getHostEmail().trim().isEmpty()) {
                    String[] hostEmails = optDetails.get().getHostEmail().split(",");
                    for (String e : hostEmails) {
                        if (!e.trim().isEmpty()) {
                            recipientEmails.add(e.trim());
                        }
                    }
                }

                if (recipientEmails.isEmpty()) {
                    log.warn("   ⚠️ No email recipients found for meeting {}.", meetingId);
                    return;
                }

                String recipients = String.join(",", recipientEmails);
                String topic = optDetails.map(MeetingDetails::getTopic).orElse("Zoom Meeting");

                emailService.sendMeetingSummaryReady(recipients, topic, frontendUrl);

                if (optDetails.isPresent()) {
                    MeetingDetails details = optDetails.get();
                    if (aiSummaryString != null) {
                        details.setMeetingSummary(aiSummaryString.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    }
                    details.setTranscriptSent(true);
                    details.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                    meetingDetailsRepository.save(details);
                }

                log.info("   📧 Transcript summary notification sent successfully to {}", recipients);
                return;
            }

            if (attempt < 3) {
                int delay = (attempt == 1) ? 2 : 5;
                log.info("   ⏳ Transcript not found. Retrying in {} minutes...", delay);
                scheduler.schedule(() -> attemptTranscriptFetch(meetingId, uuid, attempt + 1), delay, TimeUnit.MINUTES);
            } else {
                log.error("❌ GAVE UP: Could not find transcript for {} after 3 attempts.", meetingId);
            }

        } catch (Exception e) {
            log.error("❌ Error in transcript fetch task: {}", e.getMessage());
        }
    }

    @org.springframework.transaction.annotation.Transactional
    public List<com.careq.api.model.MeetingParticipant> fetchAndSaveParticipants(String meetingId, String uuid) {
        log.info("🔍 Fetching participants for meeting UUID: {}", uuid);

        String url = videoConferenceApiConfig.getBaseUrl() + "/report/meetings/" + uuid
                + "/participants?page_size=300";
        HttpHeaders headers = getHeaders();
        HttpEntity<Void> request = new HttpEntity<>(headers);

        List<com.careq.api.model.MeetingParticipant> entities = new ArrayList<>();

        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(url, HttpMethod.GET, request,
                    new ParameterizedTypeReference<Map<String, Object>>() {
                    });

            Map<String, Object> body = response.getBody();
            if (body != null && body.containsKey("participants")) {
                List<Map<String, Object>> participants = (List<Map<String, Object>>) body.get("participants");

                meetingParticipantRepository.deleteByMeetingUuid(uuid);

                for (Map<String, Object> p : participants) {
                    com.careq.api.model.MeetingParticipant entity = new com.careq.api.model.MeetingParticipant();
                    entity.setMeetingUuid(uuid);

                    String email = (String) p.get("user_email");
                    entity.setUserEmail(email);

                    if (email != null && !email.isEmpty()) {
                        userRepository.findByEmail(email).ifPresent(user -> entity.setCareqUserId(user.getId()));
                    }

                    String joinTime = (String) p.get("join_time");
                    String leaveTime = (String) p.get("leave_time");

                    if (joinTime != null) {
                        entity.setJoinTime(com.careq.api.util.DateUtils
                                .formatUtc(java.time.ZonedDateTime.parse(joinTime).toLocalDateTime()));
                    }
                    if (leaveTime != null) {
                        entity.setLeaveTime(com.careq.api.util.DateUtils
                                .formatUtc(java.time.ZonedDateTime.parse(leaveTime).toLocalDateTime()));
                    }

                    Object durObj = p.get("duration");
                    if (durObj != null) {
                        long seconds = ((Number) durObj).longValue();
                        entity.setDuration(com.careq.api.util.DateUtils.formatDuration(seconds));
                    }

                    entity.setRegistrantId((String) p.get("registrant_id"));
                    entity.setCreatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());

                    entities.add(entity);
                }

                meetingParticipantRepository.saveAll(entities);
                log.info("✅ Saved {} participants for Meeting UUID: {}", entities.size(), uuid);
            }
        } catch (Exception e) {
            log.error("⚠️ Failed to fetch/save participants for meeting {}: {}", meetingId, e.getMessage());
        }
        return entities;
    }

    @SuppressWarnings("unchecked")
    public Set<String> getMeetingParticipants(String meetingId) {
        log.info("🔍 Fetching participants for meeting: {}", meetingId);
        String url = videoConferenceApiConfig.getBaseUrl() + "/report/meetings/" + meetingId
                + "/participants?page_size=300";
        HttpHeaders headers = getHeaders();
        HttpEntity<Void> request = new HttpEntity<>(headers);

        Set<String> participantEmails = new HashSet<>();

        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(url, HttpMethod.GET, request,
                    new ParameterizedTypeReference<Map<String, Object>>() {
                    });

            Map<String, Object> body = response.getBody();
            if (body != null && body.containsKey("participants")) {
                List<Map<String, Object>> participants = (List<Map<String, Object>>) body.get("participants");
                for (Map<String, Object> participant : participants) {
                    String email = (String) participant.get("user_email");
                    if (email != null && !email.isEmpty()) {
                        participantEmails.add(email);
                    }
                }
            }
            log.info("✅ Found {} unique email recipients for meeting {}", participantEmails.size(), meetingId);
        } catch (Exception e) {
            log.error("⚠️ Failed to fetch participants for meeting {}: {}", meetingId, e.getMessage());
        }
        return participantEmails;
    }
}
