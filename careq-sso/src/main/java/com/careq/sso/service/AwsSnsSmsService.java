package com.careq.sso.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sns.model.PublishResponse;

import jakarta.annotation.PreDestroy;

/**
 * AWS SNS implementation of SMS service
 * Activated when aws.sns.enabled=true
 */
@Service
@Slf4j
@ConditionalOnProperty(name = "aws.sns.enabled", havingValue = "true")
public class AwsSnsSmsService implements SmsService {

    private final SnsClient snsClient;

    public AwsSnsSmsService(
            @Value("${aws.credentials.access-key}") String accessKey,
            @Value("${aws.credentials.secret-key}") String secretKey,
            @Value("${aws.region}") String region) {

        AwsBasicCredentials credentials = AwsBasicCredentials.create(accessKey, secretKey);

        this.snsClient = SnsClient.builder()
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(credentials))
                .build();

        log.info("AWS SNS SMS Service initialized for region: {}", region);
    }

    @Override
    public void sendSms(String phoneNumber, String message) {
        try {
            PublishRequest request = PublishRequest.builder()
                    .phoneNumber(phoneNumber) // Must be in E.164 format: +1234567890
                    .message(message)
                    .build();

            PublishResponse response = snsClient.publish(request);

            log.info("SMS sent via AWS SNS to {}. MessageId: {}", phoneNumber, response.messageId());
        } catch (Exception e) {
            log.error("Failed to send SMS via AWS SNS to {}", phoneNumber, e);
            throw new RuntimeException("Failed to send SMS", e);
        }
    }

    @PreDestroy
    public void cleanup() {
        if (snsClient != null) {
            snsClient.close();
            log.info("AWS SNS client closed");
        }
    }
}
