package com.careq.sso.service;

/**
 * Interface for SMS service implementations
 */
public interface SmsService {

    /**
     * Send SMS to a phone number
     * 
     * @param phoneNumber Phone number in E.164 format (e.g., +1234567890)
     * @param message     SMS message content
     */
    void sendSms(String phoneNumber, String message);
}
