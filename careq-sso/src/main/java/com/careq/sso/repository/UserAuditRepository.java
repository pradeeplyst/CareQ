package com.careq.sso.repository;

import com.careq.sso.model.UserAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface UserAuditRepository extends JpaRepository<UserAudit, UUID> {

    // Find all audit logs for a user
    List<UserAudit> findByUserIdOrderByAttemptedAtDesc(UUID userId);

    // Find by action type
    List<UserAudit> findByActionOrderByAttemptedAtDesc(String action);

    // Find by action and status
    List<UserAudit> findByActionAndStatusOrderByAttemptedAtDesc(String action, String status);

    // Find by email (for failed login attempts)
    List<UserAudit> findByEmailOrderByAttemptedAtDesc(String email);

    // Find by phone number
    List<UserAudit> findByPhoneNumberOrderByAttemptedAtDesc(String phoneNumber);

    // Find by IP address
    List<UserAudit> findByIpAddressOrderByAttemptedAtDesc(String ipAddress);

    // Find failed attempts in time range
    List<UserAudit> findByStatusAndAttemptedAtAfter(String status, LocalDateTime after);

    // Count failed login attempts for email in time range
    @Query("SELECT COUNT(a) FROM UserAudit a WHERE a.email = ?1 AND a.action = 'LOGIN' AND a.status = 'FAILED' AND a.attemptedAt > ?2")
    long countFailedLoginAttempts(String email, LocalDateTime since);

    // Count failed login attempts for phone in time range
    @Query("SELECT COUNT(a) FROM UserAudit a WHERE a.phoneNumber = ?1 AND a.action = 'LOGIN' AND a.status = 'FAILED' AND a.attemptedAt > ?2")
    long countFailedLoginAttemptsByPhone(String phoneNumber, LocalDateTime since);
}
