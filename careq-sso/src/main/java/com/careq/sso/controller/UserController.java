package com.careq.sso.controller;

import com.careq.sso.model.User;
import com.careq.sso.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth/users")
public class UserController {

    @Autowired
    private UserService userService;

    @PostMapping("/register")
    public User registerUser(@RequestBody User user) {
        return userService.registerUser(user);
    }

    @PostMapping("/forgot-password")
    public void forgotPassword(@RequestParam String email) {
        userService.initiateOtpFlow(email);
    }

    @PostMapping("/reset-password")
    public String resetPassword(@RequestParam String email,
            @RequestParam String otp,
            @RequestParam String newPassword) {
        userService.resetPassword(email, otp, newPassword);
        return "Password reset successfully";
    }

    @PostMapping("/update-password-first-login")
    public String updatePasswordFirstLogin(@RequestParam String email,
            @RequestParam String otp,
            @RequestParam String newPassword) {
        userService.updateFirstLoginPassword(email, otp, newPassword);
        return "Password updated successfully. Login again.";
    }

    @PostMapping("/otp/send")
    public void sendOtp(@RequestParam String email) {
        userService.initiateOtpFlow(email);
    }

    @PostMapping("/otp/verify")
    public String verifyOtp(@RequestParam String email, @RequestParam String otp) {
        if (userService.verifyOtp(email, otp)) {
            return "OTP Verified";
        }
        throw new RuntimeException("Invalid OTP");
    }
}
