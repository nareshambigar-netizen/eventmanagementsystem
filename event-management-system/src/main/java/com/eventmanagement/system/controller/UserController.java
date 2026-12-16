package com.eventmanagement.system.controller;

import java.util.List;
import java.util.Map;
import java.time.Duration;

import com.eventmanagement.system.dto.UserRegistrationRequest;
import com.eventmanagement.system.dto.UserLoginRequest;
import com.eventmanagement.system.dto.UserLoginResponse;
import com.eventmanagement.system.dto.GoogleLoginRequest;
import com.eventmanagement.system.dto.UserResponse;
import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.service.UserService;
import com.eventmanagement.system.service.AuthRateLimitService;
import com.eventmanagement.system.service.GoogleIdentityService;
import com.eventmanagement.system.security.JwtService;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final JwtService jwtService;
    private final AuthRateLimitService rateLimits;
    private final GoogleIdentityService googleIdentityService;

    public UserController(
            UserService userService,
            JwtService jwtService,
            AuthRateLimitService rateLimits,
            GoogleIdentityService googleIdentityService) {

        this.userService = userService;
        this.jwtService = jwtService;
        this.rateLimits = rateLimits;
        this.googleIdentityService = googleIdentityService;
    }

    // Register a new user
    @PostMapping("/register")
    public UserResponse registerUser(
            @Valid @RequestBody UserRegistrationRequest request,
            HttpServletRequest servletRequest) {

        rateLimits.assertAllowed("register", request.getEmail(), servletRequest.getRemoteAddr(), 10, Duration.ofMinutes(15));
        return userService.registerUser(request);
    }

    // Log in and generate a JWT token
    @PostMapping("/login")
    public UserLoginResponse loginUser(
            @Valid @RequestBody UserLoginRequest request,
            HttpServletRequest servletRequest) {

        String ip = servletRequest.getRemoteAddr();
        rateLimits.assertAllowed("login", request.getEmail(), ip, 12, Duration.ofMinutes(15));
        rateLimits.assertNotLockedOut(request.getEmail(), ip);
        try {
            User user = userService.loginUser(
                    request.getEmail(),
                    request.getPassword()
            );
            rateLimits.clearLoginFailures(request.getEmail(), ip);
            return loginResponse(user);
        } catch (RuntimeException ex) {
            rateLimits.recordLoginFailure(request.getEmail(), ip);
            throw ex;
        }
    }

    @PostMapping("/google-login")
    public UserLoginResponse googleLogin(@Valid @RequestBody GoogleLoginRequest request,
                                         HttpServletRequest servletRequest) {
        rateLimits.assertAllowed("google-login", "client", servletRequest.getRemoteAddr(), 20, Duration.ofMinutes(15));
        return loginResponse(googleIdentityService.authenticateExistingAccount(request.credential()));
    }

    private UserLoginResponse loginResponse(User user) {
        String token = jwtService.generateToken(user.getEmail());
        UserLoginResponse response = new UserLoginResponse(user.getUserId(), user.getName(), user.getEmail(),
                user.getRole(), token, user.getMobile(),
                user.getCollege() == null ? null : user.getCollege().getCollegeName(),
                user.getDepartment(), user.getYear());
        response.setProfilePhoto(user.getProfilePhoto());
        response.setAdminScope(user.getAdminScope());
        response.setAdminApplicationStatus(user.getAdminApplicationStatus());
        response.setGender(user.getGender());
        response.setBirthDate(user.getBirthDate());
        response.setBio(user.getBio());
        return response;
    }

    // Forgot password request
    @PostMapping("/forgot-password")
    public Map<String, String> forgotPassword(@RequestBody Map<String, String> body, HttpServletRequest request) {
        String email = body.get("email");
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        rateLimits.assertAllowed("password-recovery", email, request.getRemoteAddr(), 5, Duration.ofMinutes(15));
        userService.forgotPassword(email);
        return Map.of("message", "A password reset code email has been queued. Check your inbox and spam folder shortly.");
    }

    // Reset password
    @PostMapping("/reset-password")
    public Map<String, String> resetPassword(@RequestBody Map<String, String> body, HttpServletRequest request) {
        String email = body.get("email");
        String code = body.get("code");
        String newPassword = body.get("newPassword");
        if (email == null || code == null || newPassword == null) {
            throw new IllegalArgumentException("Email, reset code, and new password are required");
        }
        rateLimits.assertAllowed("password-reset", email, request.getRemoteAddr(), 8, Duration.ofMinutes(15));
        userService.resetPassword(email, code, newPassword);
        return Map.of("message", "Password has been reset successfully. You can now log in.");
    }

    // Get all registered users safely (Admin only)
    @GetMapping
    public List<UserResponse> getAllUsers() {
        return userService.getAllUsers();
    }

    // Test protected JWT access
    @GetMapping("/test")
    public String testJwt() {
        return "JWT is valid! You accessed a protected API.";
    }

    @GetMapping("/admin-applications")
    public List<UserResponse> pendingAdminApplications() { return userService.getPendingCollegeAdmins(); }

    @PostMapping("/admin-applications/{userId}/approve")
    public UserResponse approveAdminApplication(@PathVariable Long userId) { return userService.reviewCollegeAdmin(userId, true); }

    @PostMapping("/admin-applications/{userId}/reject")
    public UserResponse rejectAdminApplication(@PathVariable Long userId) { return userService.reviewCollegeAdmin(userId, false); }

    @PutMapping("/{userId}")
    public UserResponse updateUser(@PathVariable Long userId, @RequestBody UserService.ProfileUpdateRequest request, org.springframework.security.core.Authentication auth) {
        return userService.updateUserByAdmin(userId, auth.getName(), request);
    }

    @PostMapping("/{userId}/block")
    public UserResponse blockUser(@PathVariable Long userId, org.springframework.security.core.Authentication auth) {
        return userService.setAccountStatus(userId, auth.getName(), true);
    }

    @PostMapping("/{userId}/activate")
    public UserResponse activateUser(@PathVariable Long userId, org.springframework.security.core.Authentication auth) {
        return userService.setAccountStatus(userId, auth.getName(), false);
    }

    @DeleteMapping("/{userId}")
    public Map<String, String> deleteUser(@PathVariable Long userId, org.springframework.security.core.Authentication auth) {
        userService.deleteUser(userId, auth.getName());
        return Map.of("message", "User deleted");
    }

    @PostMapping("/{userId}/role")
    public UserResponse assignRole(@PathVariable Long userId, @RequestBody Map<String, String> body, org.springframework.security.core.Authentication auth) {
        return userService.assignRole(userId, auth.getName(), body.get("role"));
    }
}
