package com.careq.api.scheduler;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.careq.api.model.MeetingDetails;
import com.careq.api.repository.MeetingDetailsRepository;
import com.careq.api.service.email.EmailService;
import com.careq.api.service.videoconference.TranscriptionService;
import com.careq.api.service.videoconference.VideoConferenceService;

import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class TranscriptScheduler {

    @org.springframework.beans.factory.annotation.Value("${careq.frontend.url}")
    private String frontendUrl;

    private final EmailService emailService;
    private final VideoConferenceService videoConferenceService;
    private final TranscriptionService transcriptionService;
    private final com.careq.api.service.videoconference.SummaryService summaryService;
    private final MeetingDetailsRepository meetingDetailsRepository;

    @Autowired
    public TranscriptScheduler(EmailService emailService,
            VideoConferenceService videoConferenceService,
            TranscriptionService transcriptionService,
            com.careq.api.service.videoconference.SummaryService summaryService,
            MeetingDetailsRepository meetingDetailsRepository) {
        this.emailService = emailService;
        this.videoConferenceService = videoConferenceService;
        this.transcriptionService = transcriptionService;
        this.summaryService = summaryService;
        this.meetingDetailsRepository = meetingDetailsRepository;
    }

    @Scheduled(fixedRate = 300000) // Run every 5 minutes (less frequent than alert)
    public void checkMeetingTranscripts() {
        log.info("⏰ Transcript Scheduler running...");

        // Check ENDED meetings first (High probability of transcript ready)
        List<MeetingDetails> endedMeetings = meetingDetailsRepository
                .findByStatusAndTranscriptSentFalseAndTranscriptCheckExhaustedFalse("COMPLETED");
        processMeetings(endedMeetings);

        // Check STARTED meetings (Detect if they ended without webhook)
        List<MeetingDetails> startedMeetings = meetingDetailsRepository
                .findByStatusAndTranscriptSentFalseAndTranscriptCheckExhaustedFalse("STARTED");
        processStaleStartedMeetings(startedMeetings);
    }

    private void processMeetings(List<MeetingDetails> meetings) {
        for (MeetingDetails meeting : meetings) {
            try {
                processSingleMeeting(meeting);
            } catch (Exception e) {
                log.error("❌ Error processing transcript for meeting {}: {}", meeting.getMeetingId(), e.getMessage());
            }
        }
    }

    private void processStaleStartedMeetings(List<MeetingDetails> meetings) {
        LocalDateTime now = LocalDateTime.now(java.time.ZoneId.of("UTC"));
        // Use ISO formatter matching the new DateUtils format
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");

        for (MeetingDetails meeting : meetings) {
            try {
                // Check if it started > 60 mins ago
                String startTimeStr = meeting.getActualStartTime(); // Prefer actual
                if (startTimeStr == null)
                    startTimeStr = meeting.getStartTime(); // Fallback to scheduled

                if (startTimeStr != null) {
                    LocalDateTime start = LocalDateTime.parse(startTimeStr, formatter);
                    long mins = ChronoUnit.MINUTES.between(start, now);

                    if (mins > 60) {
                        // Check Zoom Status
                        Map<String, Object> statusMap = videoConferenceService
                                .checkMeetingStatus(meeting.getMeetingId());
                        String zoomStatus = (String) statusMap.get("status");

                        if ("ended".equalsIgnoreCase(zoomStatus)) {
                            log.info("👀 Meeting {} indicates 'ended' in Zoom but 'STARTED' in DB. Fixing...",
                                    meeting.getMeetingId());
                            meeting.setStatus("COMPLETED");
                            meeting.setActualEndTime(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                            meeting.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                            meetingDetailsRepository.save(meeting);

                            // Now process it
                            processSingleMeeting(meeting);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("⚠️ Error checking stale status for {}: {}", meeting.getMeetingId(), e.getMessage());
            }
        }
    }

    private void processSingleMeeting(MeetingDetails meeting) {
        String meetingId = meeting.getMeetingId();
        // Use UUID if available for accuracy
        String uuid = meeting.getMeetingUuid();
        String fetchId = (uuid != null) ? uuid : meetingId;

        String downloadUrl = transcriptionService.getTranscriptDownloadUrl(fetchId);
        if (downloadUrl != null) {
            log.info("   ✅ Transcript found! Extracting text and summarizing...");
            String cleanTranscriptText = transcriptionService.getTranscriptContent(fetchId);

            String aiSummaryString = summaryService.generateMeetingSummary(cleanTranscriptText);
            if (aiSummaryString != null) {
                meeting.setMeetingSummary(aiSummaryString.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }

            // Fetch Participants
            // Since we are in Scheduler, we can use VideoConferenceService to fetch/save
            // logic reuse
            List<com.careq.api.model.MeetingParticipant> participants = videoConferenceService
                    .fetchAndSaveParticipants(meetingId, uuid);

            // Calculate Recipients
            Set<String> recipientEmails = participants.stream()
                    .map(com.careq.api.model.MeetingParticipant::getUserEmail)
                    .filter(email -> email != null && !email.isEmpty())
                    .collect(Collectors.toSet());

            // Add Host
            if (meeting.getHostEmail() != null && !meeting.getHostEmail().trim().isEmpty()) {
                String[] hostEmails = meeting.getHostEmail().split(",");
                for (String e : hostEmails) {
                    if (!e.trim().isEmpty()) {
                        recipientEmails.add(e.trim());
                    }
                }
            }

            if (!recipientEmails.isEmpty()) {
                String recipients = String.join(",", recipientEmails);
                emailService.sendMeetingSummaryReady(recipients, meeting.getTopic(), frontendUrl);

                meeting.setTranscriptSent(true);
                meeting.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                meetingDetailsRepository.save(meeting);
                log.info("   📧 Transcript summary notification sent successfully to {}", recipients);
            } else {
                meeting.setTranscriptSent(true);
                meeting.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                meetingDetailsRepository.save(meeting);
                log.info("   ⚠️ Transcript summary generated but no recipients found.");
            }
        } else {
            // Check if we should give up (e.g., 30 minutes after the meeting ended)
            try {
                if (meeting.getActualEndTime() != null) {
                    LocalDateTime now = LocalDateTime.now(java.time.ZoneId.of("UTC"));
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");
                    LocalDateTime endTime = LocalDateTime.parse(meeting.getActualEndTime(), formatter);

                    long minutesSinceEnd = ChronoUnit.MINUTES.between(endTime, now);

                    if (minutesSinceEnd > 30) {
                        log.warn("⏳ Transcript for meeting {} not found after {} mins. Marking as exhausted.",
                                meetingId, minutesSinceEnd);
                        meeting.setTranscriptCheckExhausted(true);
                        meetingDetailsRepository.save(meeting);
                    } else {
                        log.info("ℹ️ Transcript for meeting {} not ready yet. Has been {} mins since end.", meetingId,
                                minutesSinceEnd);
                    }
                }
            } catch (Exception e) {
                log.error("❌ Error calculating exhaustion time for meeting {}: {}", meetingId, e.getMessage());
            }
        }
    }
}
