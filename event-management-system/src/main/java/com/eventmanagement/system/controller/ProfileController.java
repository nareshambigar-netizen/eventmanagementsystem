package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.UserResponse;
import com.eventmanagement.system.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final UserService userService;

    public ProfileController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public UserResponse getProfile(Authentication auth) {
        return userService.getProfile(auth.getName());
    }

    @PutMapping
    public UserResponse updateProfile(@RequestBody UserService.ProfileUpdateRequest request, Authentication auth) {
        return userService.updateProfile(auth.getName(), request);
    }

    @PostMapping("/change-password")
    public Map<String, String> changePassword(@RequestBody Map<String, String> body, Authentication auth) {
        String currentPassword = body.get("currentPassword");
        String newPassword = body.get("newPassword");
        if (currentPassword == null || newPassword == null) {
            throw new IllegalArgumentException("Current password and new password are required");
        }
        userService.changePassword(auth.getName(), currentPassword, newPassword);
        return Map.of("message", "Password changed successfully");
    }

    @PostMapping("/change-password-mobile-otp")
    public Map<String, String> changePasswordWithMobileOtp(@RequestBody Map<String, String> body, Authentication auth) {
        String token = body.get("mobileVerificationToken");
        String newPassword = body.get("newPassword");
        if (token == null || newPassword == null) {
            throw new IllegalArgumentException("Mobile verification token and new password are required");
        }
        userService.changePasswordWithMobileOtp(auth.getName(), token, newPassword);
        return Map.of("message", "Password updated successfully via mobile OTP");
    }
}
