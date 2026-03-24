package com.careq.api.service.videoconference;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class TranscriptionService {

    private final VideoConferenceApiConfig videoConferenceApiConfig;
    private final VideoConferenceAuthService videoConferenceAuthService;
    private final RestTemplate restTemplate;

    @Autowired
    public TranscriptionService(VideoConferenceApiConfig videoConferenceApiConfig,
            VideoConferenceAuthService videoConferenceAuthService) {
        this.videoConferenceApiConfig = videoConferenceApiConfig;
        this.videoConferenceAuthService = videoConferenceAuthService;
        this.restTemplate = new RestTemplate();
    }

    /**
     * Get all recordings for a specific meeting
     */
    public Map<String, Object> getMeetingRecordings(String meetingId) {
        String url = videoConferenceApiConfig.getBaseUrl() + "/meetings/" + meetingId + "/recordings";
        HttpHeaders headers = getHeaders();
        HttpEntity<Void> request = new HttpEntity<>(headers);

        log.info("🎥 Fetching recordings for meeting: {}", meetingId);

        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    url, HttpMethod.GET, request,
                    new ParameterizedTypeReference<Map<String, Object>>() {
                    });
            return response.getBody();
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            log.warn(
                    "⚠️ No recordings found for meeting {}: 404 Not Found (This is expected if recording wasn't processed yet).",
                    meetingId);
            return null; // Return null instead of throwing
        } catch (Exception e) {
            log.error("❌ Error fetching recordings for meeting {}: {}", meetingId, e.getMessage());
            throw new RuntimeException("Failed to fetch recordings: " + e.getMessage());
        }
    }

    /**
     * Get transcript download URL from meeting recordings
     */
    public String getTranscriptDownloadUrl(String meetingId) {
        Map<String, Object> recordings = getMeetingRecordings(meetingId);

        if (recordings == null || !recordings.containsKey("recording_files")) {
            log.info("ℹ️ No recordings available for meeting {} yet.", meetingId);
            return null; // Return null instead of throwing
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> recordingFiles = (List<Map<String, Object>>) recordings.get("recording_files");

        // Find audio transcript file
        for (Map<String, Object> file : recordingFiles) {
            String recordingType = (String) file.get("recording_type");
            String fileType = (String) file.get("file_type"); // helpful to log
            log.info("   🔍 Checking file: ID={}, Type={}, FileType={}", file.get("id"), recordingType, fileType);

            if ("audio_transcript".equals(recordingType)) {
                String downloadUrl = (String) file.get("download_url");
                log.info("📝 Found transcript download URL for meeting {}: {}", meetingId, downloadUrl);
                return downloadUrl;
            }
        }

        log.warn("❌ No 'audio_transcript' file found among {} recordings for meeting {}", recordingFiles.size(),
                meetingId);
        // THROW EXCEPTION so the caller knows it failed
        log.warn("❌ No 'audio_transcript' file found among {} recordings for meeting {}", recordingFiles.size(),
                meetingId);
        return null; // Return null instead of throwing
    }

    /**
     * Download and extract transcript content
     */
    public String getTranscriptContent(String meetingId) {
        String downloadUrl = getTranscriptDownloadUrl(meetingId);

        HttpHeaders headers = getHeaders();
        HttpEntity<Void> request = new HttpEntity<>(headers);

        log.info("📥 Downloading transcript content for meeting: {}", meetingId);

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    downloadUrl, HttpMethod.GET, request, String.class);

            String transcriptContent = response.getBody();
            if (transcriptContent != null) {
                // Clean up the transcript content (remove WEBVTT headers, format timestamps)
                String cleanedContent = cleanTranscriptContent(transcriptContent);
                log.info("✅ Successfully extracted transcript for meeting: {}", meetingId);
                return cleanedContent;
            }

            throw new RuntimeException("Empty transcript content received");

        } catch (Exception e) {
            log.error("❌ Error downloading transcript for meeting {}: {}", meetingId, e.getMessage());
            throw new RuntimeException("Failed to download transcript: " + e.getMessage());
        }
    }

    /**
     * Get all available transcript files for a user
     */
    public List<Map<String, Object>> getUserTranscripts(String userId) {
        String url = videoConferenceApiConfig.getBaseUrl() + "/users/" + userId + "/recordings";
        HttpHeaders headers = getHeaders();
        HttpEntity<Void> request = new HttpEntity<>(headers);

        log.info("📋 Fetching all recordings for user: {}", userId);

        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    url, HttpMethod.GET, request,
                    new ParameterizedTypeReference<Map<String, Object>>() {
                    });

            Map<String, Object> responseBody = response.getBody();
            if (responseBody != null && responseBody.containsKey("meetings")) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> meetings = (List<Map<String, Object>>) responseBody.get("meetings");

                // Filter meetings that have transcripts
                return meetings.stream()
                        .filter(this::hasTranscript)
                        .collect(Collectors.toList());
            }

            return List.of();

        } catch (Exception e) {
            log.error("❌ Error fetching user recordings for {}: {}", userId, e.getMessage());
            throw new RuntimeException("Failed to fetch user recordings: " + e.getMessage());
        }
    }

    /**
     * Check if a meeting has transcript available
     */
    private boolean hasTranscript(Map<String, Object> meeting) {
        if (!meeting.containsKey("recording_files")) {
            return false;
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> recordingFiles = (List<Map<String, Object>>) meeting.get("recording_files");

        return recordingFiles.stream()
                .anyMatch(file -> "audio_transcript".equals(file.get("recording_type")));
    }

    /**
     * Clean and format transcript content
     */
    private String cleanTranscriptContent(String rawContent) {
        if (rawContent == null || rawContent.trim().isEmpty()) {
            return "";
        }

        // Remove WEBVTT header and format the content
        String[] lines = rawContent.split("\\r?\\n");
        StringBuilder cleanedContent = new StringBuilder();

        boolean skipHeader = true;
        for (String line : lines) {
            line = line.trim();

            // Skip WEBVTT header and empty lines at the beginning
            if (skipHeader && (line.isEmpty() || line.startsWith("WEBVTT") || line.matches("\\d+"))) {
                if (line.contains("-->")) {
                    skipHeader = false;
                }
                continue;
            }

            // Skip timestamp lines
            if (line.matches("\\d+") || line.contains("-->")) {
                continue;
            }

            // Add speaker content
            if (!line.isEmpty()) {
                cleanedContent.append(line).append("\n");
            }
        }

        return cleanedContent.toString().trim();
    }

    /**
     * Get raw transcript bytes from download URL
     */
    public byte[] getRawTranscriptBytes(String downloadUrl) {
        HttpHeaders headers = getHeaders();
        // IMPORTANT: For binary download, we might need a different Accept header or
        // none at all,
        // but typically the default headers with the Bearer token are sufficient.
        // However, we should be careful about the return type.
        HttpEntity<Void> request = new HttpEntity<>(headers);

        try {
            ResponseEntity<byte[]> response = restTemplate.exchange(
                    downloadUrl, HttpMethod.GET, request, byte[].class);

            return response.getBody() != null ? response.getBody() : new byte[0];

        } catch (Exception e) {
            log.error("❌ Error downloading raw transcript bytes: {}", e.getMessage());
            throw new RuntimeException("Failed to download raw transcript: " + e.getMessage());
        }
    }

    private HttpHeaders getHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(videoConferenceAuthService.getAccessToken());
        return headers;
    }
}
