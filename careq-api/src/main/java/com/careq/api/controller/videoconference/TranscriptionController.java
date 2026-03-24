package com.careq.api.controller.videoconference;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.careq.api.service.videoconference.TranscriptionService;

import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/transcription")
@Slf4j
public class TranscriptionController {

    private final TranscriptionService transcriptionService;

    @Autowired
    public TranscriptionController(TranscriptionService transcriptionService) {
        this.transcriptionService = transcriptionService;
    }

    @GetMapping("/{meetingId}/download")
    public ResponseEntity<Resource> downloadTranscript(@PathVariable String meetingId) {
        log.info("📥 Request to download transcript for meeting: {}", meetingId);

        try {
            // 1. Get the download URL for the transcript
            String downloadUrl = transcriptionService.getTranscriptDownloadUrl(meetingId);

            // 2. Fetch the raw bytes
            byte[] fileData = transcriptionService.getRawTranscriptBytes(downloadUrl);

            // 3. Create a resource
            ByteArrayResource resource = new ByteArrayResource(fileData);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"transcript_" + meetingId + ".vtt\"")
                    .contentLength(fileData.length)
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(resource);

        } catch (Exception e) {
            log.error("❌ Failed to download transcript: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
