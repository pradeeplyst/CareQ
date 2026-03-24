package com.careq.sso.service;

import com.careq.sso.model.UserAudit;
import com.careq.sso.model.User;
import com.careq.sso.repository.UserAuditRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Service for logging user audit events
 */
@Service
@Slf4j
public class AuditService {

    @Autowired
    private UserAuditRepository auditRepository;

    /**
     * Log user creation event
     */
    public void logUserCreated(User user, String ipAddress, String userAgent) {
        UserAudit audit = new UserAudit();
        audit.setUserId(user.getId());
        audit.setEmail(user.getEmail());
        audit.setPhoneNumber(user.getPhoneNumber());
        audit.setAction("USER_CREATED");
        audit.setRole(user.getRole());
        audit.setIpAddress(ipAddress);
        audit.setUserAgent(userAgent);
        audit.setStatus("SUCCESS");

        auditRepository.save(audit);
        log.info("Audit log created for USER_CREATED: userId={}", user.getId());
    }

    /**
     * Log password set event
     */
    public void logPasswordSet(User user, String ipAddress, String userAgent) {
        UserAudit audit = new UserAudit();
        audit.setUserId(user.getId());
        audit.setEmail(user.getEmail());
        audit.setPhoneNumber(user.getPhoneNumber());
        audit.setAction("PASSWORD_SET");
        audit.setRole(user.getRole());
        audit.setIpAddress(ipAddress);
        audit.setUserAgent(userAgent);
        audit.setStatus("SUCCESS");

        auditRepository.save(audit);
        log.info("Audit log created for PASSWORD_SET: userId={}", user.getId());
    }

    /**
     * Log successful login
     */
    public void logLoginSuccess(User user, String ipAddress, String userAgent) {
        UserAudit audit = new UserAudit();
        audit.setUserId(user.getId());
        audit.setEmail(user.getEmail());
        audit.setPhoneNumber(user.getPhoneNumber());
        audit.setAction("LOGIN");
        audit.setRole(user.getRole());
        audit.setIpAddress(ipAddress);
        audit.setUserAgent(userAgent);
        audit.setStatus("SUCCESS");

        auditRepository.save(audit);
        log.info("Audit log created for LOGIN: userId={}", user.getId());
    }

    /**
     * Log failed login attempt
     */
    public void logLoginFailure(String emailOrPhone, String ipAddress, String userAgent, String failureReason) {
        UserAudit audit = new UserAudit();
        // Determine if it's email or phone
        if (emailOrPhone.contains("@")) {
            audit.setEmail(emailOrPhone);
        } else {
            audit.setPhoneNumber(emailOrPhone);
        }
        audit.setAction("LOGIN");
        audit.setIpAddress(ipAddress);
        audit.setUserAgent(userAgent);
        audit.setStatus("FAILED");
        audit.setFailureReason(failureReason);

        auditRepository.save(audit);
        log.warn("Audit log created for FAILED LOGIN: {}", emailOrPhone);
    }

    /**
     * Log logout event
     */
    public void logLogout(User user, String ipAddress, String userAgent) {
        UserAudit audit = new UserAudit();
        audit.setUserId(user.getId());
        audit.setEmail(user.getEmail());
        audit.setPhoneNumber(user.getPhoneNumber());
        audit.setAction("LOGOUT");
        audit.setRole(user.getRole());
        audit.setIpAddress(ipAddress);
        audit.setUserAgent(userAgent);
        audit.setStatus("SUCCESS");

        auditRepository.save(audit);
        log.info("Audit log created for LOGOUT: userId={}", user.getId());
    }

    /**
     * Check if account should be locked due to too many failed attempts
     */
    public boolean shouldLockAccount(String emailOrPhone) {
        LocalDateTime fifteenMinutesAgo = LocalDateTime.now().minusMinutes(15);

        long failedAttempts;
        if (emailOrPhone.contains("@")) {
            failedAttempts = auditRepository.countFailedLoginAttempts(emailOrPhone, fifteenMinutesAgo);
        } else {
            failedAttempts = auditRepository.countFailedLoginAttemptsByPhone(emailOrPhone, fifteenMinutesAgo);
        }

        // Lock after 5 failed attempts in 15 minutes
        return failedAttempts >= 5;
    }
}
