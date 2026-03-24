package com.careq.sso.service;

import com.careq.sso.model.NotificationTemplate;
import com.careq.sso.model.NotificationType;
import com.careq.sso.model.SystemConfig;
import com.careq.sso.repository.NotificationTemplateRepository;
import com.careq.sso.repository.NotificationTypeRepository;
import com.careq.sso.repository.SystemConfigRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
public class NotificationTemplateService {

    @Autowired
    private NotificationTemplateRepository templateRepository;

    @Autowired
    private NotificationTypeRepository typeRepository;

    @Autowired
    private SystemConfigRepository configRepository;

    /**
     * Render a notification template with system config and user variables
     * 
     * @param organizationId Organization ID for system config
     * @param typeCode       Notification type code (e.g., SET_PASSWORD,
     *                       EMAIL_VERIFICATION)
     * @param userVariables  User-specific variables (e.g., firstName,
     *                       setPasswordLink)
     * @return Rendered template with all variables replaced
     */
    public RenderedTemplate renderTemplate(UUID organizationId, String typeCode, Map<String, String> userVariables) {
        // 1. Get notification type
        NotificationType notificationType = typeRepository.findByTypeCode(typeCode)
                .orElseThrow(() -> new IllegalArgumentException("Notification type not found: " + typeCode));

        // 2. Get active template for this type
        NotificationTemplate template = templateRepository
                .findByNotificationTypeIdAndIsActiveTrue(notificationType.getId())
                .orElseThrow(() -> new IllegalArgumentException("No active template found for type: " + typeCode));

        // 3. Load system config variables
        Map<String, String> systemConfig = loadSystemConfig(organizationId);

        // 4. Render subject (if applicable)
        String renderedSubject = null;
        if (template.getSubject() != null) {
            renderedSubject = replaceVariables(template.getSubject(), systemConfig, userVariables);
        }

        // 5. Render body
        String renderedBody = replaceVariables(template.getBodyTemplate(), systemConfig, userVariables);

        log.debug("System Config used for rendering: {}", systemConfig);
        log.debug("User Variables used for rendering: {}", userVariables);
        log.info("Rendered template for type: {}, organization: {}", typeCode, organizationId);

        return new RenderedTemplate(renderedSubject, renderedBody, notificationType.getCategory());
    }

    /**
     * Replace both system config variables (${VAR}) and user variables ({{var}})
     */
    private String replaceVariables(String template, Map<String, String> systemConfig,
            Map<String, String> userVariables) {
        String result = template;

        // Replace system config variables: ${VAR}
        for (Map.Entry<String, String> entry : systemConfig.entrySet()) {
            String placeholder = "${" + entry.getKey() + "}";
            result = result.replace(placeholder, entry.getValue());
        }

        // Replace user variables: {{var}}
        for (Map.Entry<String, String> entry : userVariables.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            result = result.replace(placeholder, entry.getValue());
        }

        return result;
    }

    /**
     * Load all active system config for an organization
     */
    private Map<String, String> loadSystemConfig(UUID organizationId) {
        return configRepository.findByOrganizationIdAndIsActive(organizationId, true)
                .stream()
                .collect(Collectors.toMap(
                        SystemConfig::getConfigKey,
                        SystemConfig::getConfigValue));
    }

    /**
     * DTO for rendered template
     */
    public static class RenderedTemplate {
        private final String subject;
        private final String body;
        private final String category; // EMAIL, SMS, PUSH

        public RenderedTemplate(String subject, String body, String category) {
            this.subject = subject;
            this.body = body;
            this.category = category;
        }

        public String getSubject() {
            return subject;
        }

        public String getBody() {
            return body;
        }

        public String getCategory() {
            return category;
        }
    }
}
