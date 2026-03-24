package com.careq.sso.repository;

import com.careq.sso.model.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificationTypeRepository extends JpaRepository<NotificationType, UUID> {

    // Find by type code
    Optional<NotificationType> findByTypeCode(String typeCode);

    // Find by category
    List<NotificationType> findByCategory(String category);

    // Find all active notification types
    List<NotificationType> findByIsActive(boolean isActive);

    // Find by category and active status
    List<NotificationType> findByCategoryAndIsActive(String category, boolean isActive);
}
