package com.careq.sso.repository;

import com.careq.sso.model.NotificationTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificationTemplateRepository extends JpaRepository<NotificationTemplate, UUID> {

    // Find active template by notification type ID
    Optional<NotificationTemplate> findByNotificationTypeIdAndIsActiveTrue(UUID notificationTypeId);

    // Find all templates for a notification type
    List<NotificationTemplate> findByNotificationTypeId(UUID notificationTypeId);

    // Find all active templates
    List<NotificationTemplate> findByIsActive(boolean isActive);

    // Find template by name
    Optional<NotificationTemplate> findByTemplateName(String templateName);
}
