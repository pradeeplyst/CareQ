package com.careq.api.service.videoconference;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class SummaryService {

    @Value("${google.gemini.api-key}")
    private String geminiApiKey;

    private final RestTemplate restTemplate;

    public SummaryService() {
        this.restTemplate = new RestTemplate();
    }

    /**
     * Calls the Google Gemini API to generate a meeting summary based on the
     * transcript.
     * 
     * @param transcript The clean text from the VTT file.
     * @return The markdown string of the meeting summary.
     */
    public String generateMeetingSummary(String transcript) {
        if (transcript == null || transcript.trim().isEmpty()) {
            return "No transcript content available to summarize.";
        }

        if (geminiApiKey == null || geminiApiKey.trim().isEmpty() || geminiApiKey.startsWith("${")) {
            log.error("❌ Gemini API Key is not configured. Returning raw transcript.");
            return "## AI Summary Unavailable\n\nThe AI Summarization feature is not configured. Below is the raw transcript:\n\n"
                    + transcript;
        }

        log.info("🤖 Sending transcript to Gemini AI for summarization...");

        try {
            // Using gemini-2.5-flash as confirmed by models_list.json for this API key
            String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key="
                    + geminiApiKey;

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            String prompt = "Act as a professional meeting recorder. Provide a comprehensive yet concise summary of the following transcript in Markdown format. "
                    + "Your priority is to identify and capture ALL major discussion points, key decisions, and specific commitments without getting lost in trivial details. "
                    + "Start directly with the content. Do not include any introductory or concluding conversational filler. "
                    + "Structure the output exactly as follows:\n"
                    + "- **# Meeting Summary**: A brief, high-level overview of the meeting's purpose and outcome.\n"
                    + "- **## Key Discussion Points**: Thorough but concise bullet points covering every major topic discussed.\n"
                    + "- **## Decisions & Commitments**: A clear list of agreed-upon decisions and specific tasks or follow-ups mentioned.\n\n"
                    + "Transcript:\n" + transcript;

            Map<String, Object> textPart = new HashMap<>();
            textPart.put("text", prompt);

            Map<String, Object> partsObj = new HashMap<>();
            partsObj.put("parts", Collections.singletonList(textPart));

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("contents", Collections.singletonList(partsObj));

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

            // Using ParameterizedTypeReference to avoid raw type warnings if possible,
            // but for simple Map it's still tricky without a dedicated DTO.
            // At least we can add some null checks.
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
            Map<String, Object> responseBody = response.getBody();

            if (responseBody != null && responseBody.containsKey("candidates")) {
                Object candidatesObj = responseBody.get("candidates");
                if (candidatesObj instanceof List) {
                    List<?> candidates = (List<?>) candidatesObj;
                    if (!candidates.isEmpty()) {
                        Object firstCandidateObj = candidates.get(0);
                        if (firstCandidateObj instanceof Map) {
                            Map<?, ?> firstCandidate = (Map<?, ?>) firstCandidateObj;
                            Object contentObj = firstCandidate.get("content");
                            if (contentObj instanceof Map) {
                                Map<?, ?> content = (Map<?, ?>) contentObj;
                                Object partsObjList = content.get("parts");
                                if (partsObjList instanceof List) {
                                    List<?> parts = (List<?>) partsObjList;
                                    if (!parts.isEmpty() && parts.get(0) instanceof Map) {
                                        Map<?, ?> firstPart = (Map<?, ?>) parts.get(0);
                                        Object generatedTextObj = firstPart.get("text");
                                        if (generatedTextObj instanceof String) {
                                            String generatedText = (String) generatedTextObj;
                                            log.info("✅ Gemini Meeting Summary generated successfully.");
                                            return generatedText;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            log.warn("⚠️ Gemini returned an unexpected payload structure or empty response.");
            return "## Could Not Generate Summary\n\nThere was an issue processing the AI response. Below is the raw transcript:\n\n"
                    + transcript;

        } catch (Exception e) {
            log.error("❌ Error generating meeting summary via Gemini: {}", e.getMessage(), e);
            return "## Summary Generation Failed\n\n"
                    + "**Technical Detail:** " + e.getClass().getSimpleName() + ": " + e.getMessage() + "\n\n"
                    + "An error occurred while generating the AI summary. Below is the raw transcript:\n\n"
                    + transcript;
        }
    }

    /**
     * Reads a meeting summary from bytes stored in the database.
     * 
     * @param bytes The binary data from the DB
     * @return The raw markdown string content
     */
    public String readSummaryFromBytes(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }
}
