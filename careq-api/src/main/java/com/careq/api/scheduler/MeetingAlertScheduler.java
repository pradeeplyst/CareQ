package com.careq.api.scheduler;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.careq.api.model.MeetingDetails;
import com.careq.api.repository.MeetingDetailsRepository;
import com.careq.api.repository.UserRepository;
import com.careq.api.service.email.EmailService;
import com.careq.api.model.User;

import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class MeetingAlertScheduler {

    @org.springframework.beans.factory.annotation.Value("${careq.frontend.url}")
    private String frontendUrl;

    private final EmailService emailService;
    private final MeetingDetailsRepository meetingDetailsRepository;
    private final UserRepository userRepository;

    @Autowired
    public MeetingAlertScheduler(EmailService emailService, MeetingDetailsRepository meetingDetailsRepository,
            UserRepository userRepository) {
        this.emailService = emailService;
        this.meetingDetailsRepository = meetingDetailsRepository;
        this.userRepository = userRepository;
    }

    @Scheduled(fixedRate = 60000) // Run every minute
    public void checkUpcomingMeetings() {
        // Find only scheduled meetings that are not yet notified
        List<MeetingDetails> meetings = meetingDetailsRepository.findByStatusAndIsNotifiedFalse("SCHEDULED");

        LocalDateTime now = LocalDateTime.now(java.time.ZoneId.of("UTC"));
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");

        for (MeetingDetails meeting : meetings) {
            String startTimeStr = meeting.getStartTime();
            if (startTimeStr == null || startTimeStr.isEmpty()) {
                continue;
            }

            try {
                LocalDateTime startTime = LocalDateTime.parse(startTimeStr, formatter);
                long minutesUntilStart = ChronoUnit.MINUTES.between(now, startTime);

                // Notify if meeting is starting in 10-11 minutes
                if (minutesUntilStart >= 9 && minutesUntilStart <= 11) {
                    log.info("🔔 Triggering alert for meeting: {}", meeting.getTopic());

                    // Find out who needs to be notified dynamically instead of hardcoded strings
                    Set<String> notifyEmails = new HashSet<>();

                    // Helper to add only valid emails
                    java.util.function.Consumer<String> addIfValidEmail = (email) -> {
                        if (email != null && !email.trim().isEmpty() && email.contains("@")) {
                            notifyEmails.add(email.trim());
                        }
                    };

                    String createdBy = meeting.getCreatedBy();
                    if (createdBy != null && !createdBy.trim().isEmpty()) {
                        if (createdBy.contains("@")) {
                            addIfValidEmail.accept(createdBy);
                        } else {
                            try {
                                java.util.UUID userUuid = java.util.UUID.fromString(createdBy.trim());
                                java.util.Optional<User> userOpt = userRepository.findById(userUuid);
                                if (userOpt.isPresent() && userOpt.get().getEmail() != null) {
                                    addIfValidEmail.accept(userOpt.get().getEmail());
                                }
                            } catch (IllegalArgumentException e) {
                                // Not a UUID or Email, ignore
                            }
                        }
                    }

                    if (meeting.getHostEmail() != null && !meeting.getHostEmail().isEmpty()) {
                        String[] hostEmails = meeting.getHostEmail().split(",");
                        for (String host : hostEmails) {
                            addIfValidEmail.accept(host);
                        }
                    }

                    if (meeting.getDoctorEmail() != null && !meeting.getDoctorEmail().isEmpty()) {
                        String[] doctorEmails = meeting.getDoctorEmail().split(",");
                        for (String doctor : doctorEmails) {
                            addIfValidEmail.accept(doctor);
                        }
                    }

                    if (meeting.getNurseEmail() != null && !meeting.getNurseEmail().isEmpty()) {
                        String[] nurseEmails = meeting.getNurseEmail().split(",");
                        for (String nurse : nurseEmails) {
                            addIfValidEmail.accept(nurse);
                        }
                    }

                    if (!notifyEmails.isEmpty()) {
                        String recipients = String.join(",", notifyEmails);
                        emailService.sendMeetingReminder(recipients, meeting.getTopic(), meeting.getAgenda(),
                                meeting.getStartTime(), meeting.getScheduledTimeRange(), frontendUrl);

                        // Mark as notified so we don't spam
                        meeting.setNotified(true);
                        meetingDetailsRepository.save(meeting);
                    } else {
                        log.warn("⚠️ No associated users found to notify for meeting: {}", meeting.getTopic());
                    }
                }
            } catch (Exception e) {
                log.error("❌ Error processing alert for meeting {}: {}", meeting.getMeetingId(), e.getMessage());
            }
        }
    }
}
