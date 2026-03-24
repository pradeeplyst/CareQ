package com.careq.api.service.email;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class EmailService {

    private final JavaMailSender javaMailSender;

    @Value("${spring.mail.username}")
    private String senderEmail;

    @Autowired
    public EmailService(JavaMailSender javaMailSender) {
        this.javaMailSender = javaMailSender;
    }

    public void sendEmailWithAttachment(String to, String subject, String body, String fileName,
            byte[] attachmentData) {
        try {
            jakarta.mail.internet.MimeMessage message = javaMailSender.createMimeMessage();
            org.springframework.mail.javamail.MimeMessageHelper helper = new org.springframework.mail.javamail.MimeMessageHelper(
                    message, true);

            helper.setFrom(senderEmail);
            helper.setTo(to.split(","));
            helper.setSubject(subject);
            helper.setText(body);

            helper.addAttachment(fileName, new org.springframework.core.io.ByteArrayResource(attachmentData));

            javaMailSender.send(message);
            log.info("📧 Sent email with attachment to: {}", to);
        } catch (Exception e) {
            log.error("❌ Failed to send email with attachment to {}: {}", to, e.getMessage());
        }
    }

    public void sendMeetingReminder(String to, String topic, String agenda, String startTime, String scheduledTimeRange,
            String frontendUrl) {
        try {
            org.springframework.mail.SimpleMailMessage message = new org.springframework.mail.SimpleMailMessage();
            message.setFrom(senderEmail);
            message.setTo(to.split(",")); // Handle multiple recipients
            message.setSubject("Upcoming CareQ Meeting Reminder: " + topic);

            StringBuilder emailBody = new StringBuilder();
            emailBody.append("Hello,\n\n");
            emailBody.append("This is a reminder that your scheduled meeting '").append(topic)
                    .append("' will be starting in approximately 10 minutes.\n\n");

            if (scheduledTimeRange != null && !scheduledTimeRange.isEmpty()) {
                emailBody.append("Meeting Time: ").append(scheduledTimeRange).append("\n");
            } else if (startTime != null && !startTime.isEmpty()) {
                emailBody.append("Start Time: ").append(startTime).append(" UTC\n");
            }

            if (agenda != null && !agenda.isEmpty()) {
                emailBody.append("Agenda: ").append(agenda).append("\n");
            }

            emailBody.append(
                    "\nTo ensure a smooth experience, please log in to the CareQ platform 5 minutes before the meeting to verify that your microphone and speakers are working correctly.\n\n");
            emailBody.append("How to join your meeting:\n");
            emailBody.append("1. Go to the CareQ Portal: ").append(frontendUrl).append("\n");
            emailBody.append("2. Log in to your account.\n");
            emailBody.append("3. Navigate to Appointments -> Upcoming.\n");
            emailBody.append("4. Click the 'Join' button next to your meeting.\n\n");

            emailBody.append("We look forward to seeing you shortly.\n\n");
            emailBody.append("Best regards,\n");
            emailBody.append("CareQ Team");

            message.setText(emailBody.toString());

            javaMailSender.send(message);
            log.info("📧 Sent meeting reminder to: {}", to);
        } catch (Exception e) {
            log.error("❌ Failed to send meeting reminder to {}: {}", to, e.getMessage());
        }
    }

    public void sendMeetingSummaryReady(String to, String topic, String frontendUrl) {
        try {
            org.springframework.mail.SimpleMailMessage message = new org.springframework.mail.SimpleMailMessage();
            message.setFrom(senderEmail);
            message.setTo(to.split(","));
            message.setSubject("Meeting Summary Ready: " + topic);

            StringBuilder emailBody = new StringBuilder();
            emailBody.append("Hello,\n\n");
            emailBody.append("The Meeting Summary for your recent appointment '").append(topic)
                    .append("' is now ready to view.\n\n");

            emailBody.append(
                    "To ensure the privacy and security of your medical data, we do not attach summaries directly to emails.\n\n");
            emailBody.append("How to access your meeting summary:\n");
            emailBody.append("1. Go to the CareQ Portal: ").append(frontendUrl).append("\n");
            emailBody.append("2. Log in securely to your account.\n");
            emailBody.append("3. Navigate to Appointments -> Past.\n");
            emailBody.append("4. Expand the Care Plan for this meeting and click 'View Meeting Logs'.\n\n");

            emailBody.append("Best regards,\n");
            emailBody.append("CareQ Team");

            message.setText(emailBody.toString());

            javaMailSender.send(message);
            log.info("📧 Sent meeting summary notification to: {}", to);
        } catch (Exception e) {
            log.error("❌ Failed to send meeting summary notification to {}: {}", to, e.getMessage());
        }
    }
}
