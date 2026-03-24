package com.careq.sso.service;

import com.careq.sso.service.NotificationTemplateService.RenderedTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/**
 * Unified notification service for sending emails and SMS
 */
@Service("notificationServiceImpl")
@Slf4j
public class NotificationServiceImpl {

    @Autowired
    private NotificationTemplateService templateService;

    @Autowired
    private JavaMailSender mailSender;

    @Autowired(required = false) // May not be configured
    private SmsService smsService;

    @Value("${spring.mail.username}")
    private String fromEmail;

    /**
     * Send templated email notification
     * 
     * @param organizationId Organization ID for system config
     * @param typeCode       Notification type code (e.g., SET_PASSWORD)
     * @param toEmail        Recipient email address
     * @param variables      User-specific variables
     */
    public void sendTemplatedEmail(UUID organizationId, String typeCode, String toEmail,
            Map<String, String> variables) {
        try {
            // Render template
            RenderedTemplate rendered = templateService.renderTemplate(organizationId, typeCode, variables);

            if (!"EMAIL".equals(rendered.getCategory())) {
                throw new IllegalArgumentException("Template type " + typeCode + " is not for EMAIL");
            }

            // Send email
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject(rendered.getSubject());
            message.setText(rendered.getBody());

            mailSender.send(message);

            log.info("Email sent successfully to {} for type {}", toEmail, typeCode);
        } catch (Exception e) {
            log.error("Failed to send email to {} for type {}", toEmail, typeCode, e);
            throw new RuntimeException("Failed to send email notification", e);
        }
    }

    /**
     * Send templated SMS notification
     * 
     * @param organizationId Organization ID for system config
     * @param typeCode       Notification type code (e.g., SET_PASSWORD_SMS)
     * @param phoneNumber    Recipient phone number (E.164 format)
     * @param variables      User-specific variables
     */
    public void sendTemplatedSMS(UUID organizationId, String typeCode, String phoneNumber,
            Map<String, String> variables) {
        try {
            if (smsService == null) {
                log.warn("SMS service not configured. SMS to {} not sent for type {}", phoneNumber, typeCode);
                // Store in pending_sms table for manual sending (future enhancement)
                return;
            }

            // Render template
            RenderedTemplate rendered = templateService.renderTemplate(organizationId, typeCode, variables);

            if (!"SMS".equals(rendered.getCategory())) {
                throw new IllegalArgumentException("Template type " + typeCode + " is not for SMS");
            }

            // Send SMS
            smsService.sendSms(phoneNumber, rendered.getBody());

            log.info("SMS sent successfully to {} for type {}", phoneNumber, typeCode);
        } catch (Exception e) {
            log.error("Failed to send SMS to {} for type {}", phoneNumber, typeCode, e);
            throw new RuntimeException("Failed to send SMS notification", e);
        }
    }
}
