package com.careq.sso.service;

import com.careq.sso.dto.UserRegistrationRequest;
import com.careq.sso.model.User;
import com.careq.sso.model.Organization;
import com.careq.sso.repository.UserRepository;
import com.careq.sso.repository.OrganizationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final KeycloakService keycloakService;
    private final NotificationService notificationService;

    // In-memory OTP storage for simplification (Production should use Redis/DB)
    private final Map<String, String> otpStorage = new ConcurrentHashMap<>();

    public User registerUser(User user) {
        if (userRepository.findByEmail(user.getEmail()).isPresent()) {
            throw new RuntimeException("User already exists");
        }

        // Create user in Keycloak
        UserRepresentation userRep = new UserRepresentation();
        userRep.setEmail(user.getEmail());
        userRep.setUsername(user.getEmail());
        userRep.setFirstName(user.getFirstName());
        userRep.setLastName(user.getLastName());
        keycloakService.createUser(userRep, "TempPass123!");

        User savedUser = userRepository.save(user);
        initiateOtpFlow(savedUser.getEmail());
        return savedUser;
    }

    /**
     * Register user with full DTO support
     */
    @Transactional
    public User registerUserWithDTO(UserRegistrationRequest request) {
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new RuntimeException("User already exists with email: " + request.getEmail());
        }

        // Validate organization if provided
        UUID orgId = request.getOrganizationId();
        if (orgId != null) {
            Organization organization = organizationRepository.findById(orgId)
                    .orElseThrow(() -> new RuntimeException(
                            "Organization not found with ID: " + orgId));

            if (!organization.isActive()) {
                throw new RuntimeException("Organization is not active");
            }
        }

        // Create user in Keycloak
        UserRepresentation userRep = new UserRepresentation();
        userRep.setEmail(request.getEmail());
        userRep.setUsername(request.getEmail());
        userRep.setFirstName(request.getFirstName());
        userRep.setLastName(request.getLastName());
        keycloakService.createUser(userRep, "TempPass123!");

        // Create user in CareQ DB
        User user = new User();
        user.setEmail(request.getEmail());
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setPhoneNumber(request.getPhoneNumber());
        user.setRole(request.getRole());

        User savedUser = userRepository.save(user);
        initiateOtpFlow(savedUser.getEmail());

        return savedUser;
    }

    public void initiateOtpFlow(String email) {
        if (userRepository.findByEmail(email).isEmpty()) {
            throw new RuntimeException("User not found");
        }
        String otp = generateOtp();
        otpStorage.put(email, otp);
        notificationService.sendEmail(email, "OTP Verification", "Your OTP is: " + otp);
    }

    public void resetPassword(String email, String otp, String newPassword) {
        if (!verifyOtp(email, otp)) {
            throw new RuntimeException("Invalid or Expired OTP");
        }

        keycloakService.updatePassword(email, newPassword);
        otpStorage.remove(email);
        notificationService.sendEmail(email, "Password Changed", "Your password has been successfully changed.");
    }

    public void updateFirstLoginPassword(String email, String otp, String newPassword) {
        if (!verifyOtp(email, otp)) {
            throw new RuntimeException("Invalid or Expired OTP");
        }

        keycloakService.updatePassword(email, newPassword);
        userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));

        otpStorage.remove(email);
        notificationService.sendEmail(email, "Password Set", "Your password has been set. Use it for future logins.");
    }

    private String generateOtp() {
        return String.valueOf((int) (Math.random() * 900000) + 100000);
    }

    public boolean verifyOtp(String email, String otp) {
        String storedOtp = otpStorage.get(email);
        return storedOtp != null && storedOtp.equals(otp);
    }

    public User getUserById(@lombok.NonNull UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new RuntimeException("User not found"));
    }
}
