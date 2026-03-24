package com.careq.api.scheduler;

import com.careq.api.model.MeetingDetails;
import com.careq.api.repository.MeetingDetailsRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Component
public class MissedMeetingScheduler {

    private final MeetingDetailsRepository meetingDetailsRepository;

    @Autowired
    public MissedMeetingScheduler(MeetingDetailsRepository meetingDetailsRepository) {
        this.meetingDetailsRepository = meetingDetailsRepository;
    }

    @Scheduled(fixedRate = 300000) // Run every 5 minutes
    public void checkMissedMeetings() {
        log.info("🔍 Missed Meeting Scheduler running...");

        List<MeetingDetails> scheduledMeetings = meetingDetailsRepository.findByStatus("SCHEDULED");
        if (scheduledMeetings == null || scheduledMeetings.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now(java.time.ZoneId.of("UTC"));
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");

        for (MeetingDetails meeting : scheduledMeetings) {
            try {
                if (meeting.getStartTime() != null && meeting.getDuration() != null) {
                    LocalDateTime scheduledStartTime = LocalDateTime.parse(meeting.getStartTime(), formatter);

                    int durationMinutes = 30; // default
                    try {
                        String durStr = meeting.getDuration();
                        if (durStr != null && !durStr.isEmpty()) {
                            if (durStr.contains(":")) {
                                String[] parts = durStr.split(":");
                                if (parts.length >= 2) {
                                    durationMinutes = Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
                                }
                            } else {
                                durationMinutes = Integer.parseInt(durStr.trim());
                            }
                        }
                    } catch (NumberFormatException e) {
                        log.warn("Could not parse duration '{}' for meeting {}, using default 30 mins",
                                meeting.getDuration(), meeting.getMeetingId());
                    }

                    // Allow meeting to run its full duration before marking as MISSED
                    int totalAllowedMinutes = durationMinutes;
                    LocalDateTime expirationTime = scheduledStartTime.plusMinutes(totalAllowedMinutes);

                    if (now.isAfter(expirationTime)) {
                        log.warn("🚨 Meeting {} (ID: {}) exceeded scheduled time + duration. Marking as MISSED.",
                                meeting.getTopic(), meeting.getMeetingId());

                        meeting.setStatus("MISSED");
                        meeting.setUpdatedAt(com.careq.api.util.DateUtils.getCurrentUtcFormatted());
                        meetingDetailsRepository.save(meeting);
                    }
                }
            } catch (Exception e) {
                log.error("❌ Error processing potential missed meeting {}: {}", meeting.getMeetingId(), e.getMessage());
            }
        }
    }
}
