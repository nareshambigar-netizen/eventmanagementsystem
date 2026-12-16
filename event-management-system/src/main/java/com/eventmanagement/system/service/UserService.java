package com.eventmanagement.system.service;

import java.time.LocalDateTime;
import java.util.List;
import java.security.SecureRandom;

import com.eventmanagement.system.dto.UserRegistrationRequest;
import com.eventmanagement.system.dto.UserResponse;
import com.eventmanagement.system.entity.College;
import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.security.JwtService;
import com.eventmanagement.system.repository.CollegeRepository;
import com.eventmanagement.system.repository.OrganizerRepository;
import com.eventmanagement.system.repository.RegistrationRepository;
import com.eventmanagement.system.repository.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final Logger logger = LoggerFactory.getLogger(UserService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final CollegeRepository collegeRepository;
    private final OrganizerRepository organizerRepository;
    private final RegistrationRepository registrationRepository;
    private final EmailService emailService;
    private final Msg91SmsService msg91SmsService;
    private final JwtService jwtService;

    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    public UserService(
            UserRepository userRepository,
            CollegeRepository collegeRepository,
            OrganizerRepository organizerRepository,
            RegistrationRepository registrationRepository,
            EmailService emailService,
            Msg91SmsService msg91SmsService,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.collegeRepository = collegeRepository;
        this.organizerRepository = organizerRepository;
        this.registrationRepository = registrationRepository;
        this.emailService = emailService;
        this.msg91SmsService = msg91SmsService;
        this.jwtService = jwtService;
    }

    // Register a new participant
    @Transactional
    public UserResponse registerUser(UserRegistrationRequest request) {

        String email = request.getEmail().trim().toLowerCase();
        if (!email.matches("^[A-Za-z0-9._%+-]+@gmail\\.com$")) {
            throw new IllegalArgumentException("Use a valid Gmail address ending in @gmail.com");
        }
        if (request.getMobile() == null || !request.getMobile().matches("^[6-9][0-9]{9}$")) {
            throw new IllegalArgumentException("Enter a valid 10-digit Indian mobile number");
        }
        if (msg91SmsService.isOtpConfigured() && !jwtService.isMobileVerificationTokenValid(request.getMobileVerificationToken(), request.getMobile())) {
            throw new IllegalArgumentException("Verify your mobile number with the SMS code before creating your account.");
        }

        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException("Email already registered");
        }

        if (userRepository.existsByMobile(request.getMobile())) {
            throw new RuntimeException("Mobile number already registered");
        }

        if (request.getDepartment() == null || request.getDepartment().isBlank()) throw new IllegalArgumentException("Department is required");
        College college = resolveOrCreateCollege(request.getCollegeId(), request.getCollegeName());
        boolean adminApplication = "ADMIN".equalsIgnoreCase(request.getAccountType())
                || "COLLEGE_ADMIN".equalsIgnoreCase(request.getAccountType());
        String role = adminApplication ? "ADMIN" : "STUDENT";

        User user = new User();

        user.setName(request.getName());
        user.setEmail(email);
        user.setMobile(request.getMobile());

        // Store only the BCrypt password hash
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        // Only two roles: ADMIN or STUDENT. New admin accounts stay unpermitted (scope NONE, application PENDING) until an approved admin grants permission.
        user.setRole(role);
        user.setAdminScope("NONE");
        user.setAdminApplicationStatus(adminApplication ? "PENDING" : "NONE");
        user.setAccountStatus("APPROVED");

        user.setDepartment(request.getDepartment());
        user.setYear(request.getYear());
        user.setCollege(college);

        User savedUser = userRepository.save(user);

        try {
            emailService.sendAccountCreatedEmail(savedUser.getEmail(), savedUser.getName(), savedUser.getRole());
        } catch (Exception ex) {
            logger.warn("Could not dispatch welcome email to {}", savedUser.getEmail(), ex);
        }

        return toResponse(savedUser);
    }

    // Log in an existing user
    public User loginUser(String email, String password) {

        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() ->
                        new IllegalArgumentException("You have not created an account yet with this email. Please create an account first."));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("Incorrect password. Please try again or use 'Forgot password?'.");
        }
        if ("BLOCKED".equalsIgnoreCase(user.getAccountStatus())) throw new IllegalArgumentException("This account is blocked. Contact an administrator.");
        if ("REJECTED".equalsIgnoreCase(user.getAccountStatus())) throw new IllegalArgumentException("This account was rejected. Contact an administrator if you need help.");

        return user;
    }

    private College resolveOrCreateCollege(Long collegeId, String collegeName) {
        if (collegeId != null) {
            return collegeRepository.findById(collegeId)
                    .orElseThrow(() -> new IllegalArgumentException("Selected college not found"));
        }
        if (collegeName != null && !collegeName.isBlank()) {
            String trimmed = collegeName.trim();
            return collegeRepository.findFirstByCollegeNameIgnoreCase(trimmed).orElseGet(() -> {
                College created = new College();
                created.setCollegeName(trimmed);
                created.setCollegeType("College");
                created.setState("Karnataka");
                created.setActive(true);
                return collegeRepository.save(created);
            });
        }
        throw new IllegalArgumentException("Enter or select your college");
    }

    // Fetch user profile
    @Transactional(readOnly = true)
    public UserResponse getProfile(String email) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));
        return toResponse(user);
    }

    // Update user profile
    @Transactional
    public UserResponse updateProfile(String email, ProfileUpdateRequest request) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName().trim());
        }

        if (request.getMobile() != null && !request.getMobile().isBlank()) {
            String mobile = request.getMobile().trim();
            if (!mobile.matches("^[6-9][0-9]{9}$")) {
                throw new IllegalArgumentException("Enter a valid 10-digit Indian mobile number");
            }
            if (!mobile.equals(user.getMobile()) && userRepository.existsByMobile(mobile)) {
                throw new RuntimeException("Mobile number already in use by another account");
            }
            user.setMobile(mobile);
        }

        if (request.getDepartment() != null) user.setDepartment(request.getDepartment().trim());
        if (request.getYear() != null) user.setYear(request.getYear());
        if (request.getGender() != null) user.setGender(request.getGender().trim());
        if (request.getBirthDate() != null) user.setBirthDate(request.getBirthDate());
        if (request.getBio() != null) user.setBio(request.getBio().trim());
        if (request.getWhatsappOptIn() != null) user.setWhatsappOptIn(request.getWhatsappOptIn());
        if (request.getProfilePhoto() != null) {
            user.setProfilePhoto(request.getProfilePhoto().isBlank() ? null : request.getProfilePhoto().trim());
        }

        if (request.getCollegeId() != null || (request.getCollegeName() != null && !request.getCollegeName().isBlank())) {
            user.setCollege(resolveOrCreateCollege(request.getCollegeId(), request.getCollegeName()));
        }

        return toResponse(userRepository.save(user));
    }

    // Change Password
    @Transactional
    public void changePassword(String email, String currentPassword, String newPassword) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }

        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Transactional
    public void changePasswordWithMobileOtp(String email, String mobileVerificationToken, String newPassword) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (user.getMobile() == null || !jwtService.isMobileVerificationTokenValid(mobileVerificationToken, user.getMobile())) {
            throw new IllegalArgumentException("Invalid or expired mobile verification token.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    // Request password reset
    @Transactional
    public void forgotPassword(String email) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("Account with this email does not exist"));
        if (!emailService.isMailTransportConfigured()) {
            throw new IllegalStateException(
                    "Password reset email is not configured. Set MAIL_USERNAME and MAIL_PASSWORD (a Gmail App Password) for the backend.");
        }

        // Generate 6-digit numeric reset code
        String code = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        user.setResetToken(passwordEncoder.encode(code));
        user.setResetTokenExpiry(LocalDateTime.now().plusMinutes(15));
        user.setResetAttemptCount(0);

        try {
            emailService.sendPasswordResetEmail(user.getEmail(), user.getName(), code);
        } catch (Exception ex) {
            logger.error("Could not queue password reset email for {}", user.getEmail(), ex);
            throw new IllegalStateException("We could not queue the reset code email. Check the email delivery service and try again.", ex);
        }

        userRepository.save(user);
    }

    // Reset password using token/code
    @Transactional(noRollbackFor = PasswordResetAttemptException.class)
    public void resetPassword(String email, String code, String newPassword) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("Account with this email does not exist"));

        if (user.getResetAttemptCount() >= 5) {
            throw new PasswordResetAttemptException("Too many invalid codes. Request a new reset code.");
        }

        boolean validToken = user.getResetToken() != null
                && (user.getResetToken().startsWith("$2")
                    ? passwordEncoder.matches(code.trim(), user.getResetToken())
                    : user.getResetToken().equals(code.trim()));
        if (!validToken) {
            user.setResetAttemptCount(user.getResetAttemptCount() + 1);
            userRepository.save(user);
            throw new PasswordResetAttemptException("Invalid password reset code");
        }

        if (user.getResetTokenExpiry() == null || user.getResetTokenExpiry().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Reset code has expired. Please request a new one.");
        }

        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("Password must contain at least 6 characters");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setResetToken(null);
        user.setResetTokenExpiry(null);
        user.setResetAttemptCount(0);
        userRepository.save(user);
    }

    // Fetch all users without exposing password hashes
    public List<UserResponse> getAllUsers() {

        return userRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public List<UserResponse> getPendingCollegeAdmins() {
        return userRepository.findAll().stream()
                .filter(user -> "PENDING".equalsIgnoreCase(user.getAdminApplicationStatus()))
                .map(this::toResponse)
                .toList();
    }

    public UserResponse reviewCollegeAdmin(Long userId, boolean approve) {
        User user = userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("Account request not found"));
        if (!"PENDING".equals(user.getAdminApplicationStatus())) throw new IllegalArgumentException("This account is not awaiting approval");
        user.setRole("ADMIN");
        user.setAdminScope(approve ? "PLATFORM" : "NONE");
        user.setAdminApplicationStatus(approve ? "APPROVED" : "REJECTED");
        user.setAccountStatus("APPROVED");
        User saved = userRepository.save(user);
        return toResponse(saved);
    }

    @Transactional
    public UserResponse updateUserByAdmin(Long userId, String actorEmail, ProfileUpdateRequest request) {
        User actor = requireAdmin(actorEmail);
        User user = userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (request.getName() != null && !request.getName().isBlank()) user.setName(request.getName().trim());
        if (request.getMobile() != null && !request.getMobile().isBlank()) {
            String mobile = request.getMobile().trim();
            if (!mobile.equals(user.getMobile()) && userRepository.existsByMobile(mobile)) {
                throw new IllegalArgumentException("Mobile number already in use");
            }
            user.setMobile(mobile);
        }
        if (request.getDepartment() != null) user.setDepartment(request.getDepartment().trim());
        if (request.getYear() != null) user.setYear(request.getYear());
        if (request.getCollegeId() != null) {
            user.setCollege(collegeRepository.findById(request.getCollegeId()).orElseThrow(() -> new IllegalArgumentException("College not found")));
        }
        if (actor.getUserId().equals(user.getUserId()) && request.getName() == null) {
            return toResponse(user);
        }
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse setAccountStatus(Long userId, String actorEmail, boolean blocked) {
        User actor = requireAdmin(actorEmail);
        User user = userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (actor.getUserId().equals(user.getUserId())) throw new IllegalArgumentException("You cannot block your own account");
        if (isApprovedAdmin(user) && blocked && countApprovedAdmins() <= 1) {
            throw new IllegalArgumentException("The last approved administrator account cannot be blocked");
        }
        user.setAccountStatus(blocked ? "BLOCKED" : "APPROVED");
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public void deleteUser(Long userId, String actorEmail) {
        User actor = requireAdmin(actorEmail);
        User user = userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (actor.getUserId().equals(user.getUserId())) throw new IllegalArgumentException("You cannot delete your own account");
        if ("ADMIN".equalsIgnoreCase(user.getRole())) throw new IllegalArgumentException("Administrator accounts cannot be deleted. Block the account instead.");
        if (registrationRepository.existsByUser_UserId(userId)) {
            throw new IllegalArgumentException("This user has registrations. Block the account instead of deleting it.");
        }
        userRepository.delete(user);
    }

    @Transactional
    public UserResponse assignRole(Long userId, String actorEmail, String role) {
        User actor = requireAdmin(actorEmail);
        String next = role == null ? "" : role.trim().toUpperCase();
        if (!next.equals("STUDENT") && !next.equals("ADMIN")) {
            throw new IllegalArgumentException("Role must be ADMIN or STUDENT");
        }
        User user = userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (actor.getUserId().equals(user.getUserId()) && !"ADMIN".equals(next)) {
            throw new IllegalArgumentException("You cannot remove your own administrator role");
        }
        if (isApprovedAdmin(user) && !"ADMIN".equals(next) && countApprovedAdmins() <= 1) {
            throw new IllegalArgumentException("The last approved administrator role cannot be removed");
        }
        user.setRole(next);
        user.setAdminScope("ADMIN".equals(next) ? "PLATFORM" : "NONE");
        user.setAdminApplicationStatus("NONE");
        if ("PENDING".equalsIgnoreCase(user.getAccountStatus())) user.setAccountStatus("APPROVED");
        return toResponse(userRepository.save(user));
    }

    private boolean isApprovedAdmin(User user) {
        return user != null
                && "ADMIN".equalsIgnoreCase(user.getRole())
                && user.getAdminScope() != null
                && !"NONE".equalsIgnoreCase(user.getAdminScope());
    }

    private long countApprovedAdmins() {
        return userRepository.countByRoleAndAdminScopeIgnoreCase("ADMIN", "PLATFORM")
                + userRepository.countByRoleAndAdminScopeIgnoreCase("ADMIN", "COLLEGE");
    }

    private User requireAdmin(String email) {
        User actor = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Administrator not found"));
        if (!isApprovedAdmin(actor)) throw new IllegalArgumentException("Approved administrator access is required");
        return actor;
    }

    public UserResponse toResponse(User user) {
        UserResponse response = new UserResponse(
                user.getUserId(),
                user.getName(),
                user.getEmail(),
                user.getMobile(),
                user.getRole(),
                user.getCollege() == null ? null : user.getCollege().getCollegeName(),
                user.getDepartment(),
                user.getYear()
        );
        response.setAccountStatus(user.getAccountStatus());
        response.setAdminScope(user.getAdminScope());
        response.setAdminApplicationStatus(user.getAdminApplicationStatus());
        response.setWhatsappOptIn(user.isWhatsappOptIn());
        response.setUsername(user.getUsername());
        response.setProfilePhoto(user.getProfilePhoto());
        response.setGender(user.getGender());
        response.setBirthDate(user.getBirthDate());
        response.setBio(user.getBio());
        return response;
    }

    public static class ProfileUpdateRequest {
        private String name;
        private String mobile;
        private Long collegeId;
        private String collegeName;
        private String department;
        private Integer year;
        private String profilePhoto;
        private String gender;
        private java.time.LocalDate birthDate;
        private String bio;
        private Boolean whatsappOptIn;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getMobile() { return mobile; }
        public void setMobile(String mobile) { this.mobile = mobile; }
        public Long getCollegeId() { return collegeId; }
        public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
        public String getCollegeName() { return collegeName; }
        public void setCollegeName(String collegeName) { this.collegeName = collegeName; }
        public String getDepartment() { return department; }
        public void setDepartment(String department) { this.department = department; }
        public Integer getYear() { return year; }
        public void setYear(Integer year) { this.year = year; }
        public String getProfilePhoto() { return profilePhoto; }
        public void setProfilePhoto(String profilePhoto) { this.profilePhoto = profilePhoto; }
        public String getGender() { return gender; }
        public void setGender(String gender) { this.gender = gender; }
        public java.time.LocalDate getBirthDate() { return birthDate; }
        public void setBirthDate(java.time.LocalDate birthDate) { this.birthDate = birthDate; }
        public String getBio() { return bio; }
        public void setBio(String bio) { this.bio = bio; }
        public Boolean getWhatsappOptIn() { return whatsappOptIn; }
        public void setWhatsappOptIn(Boolean value) { whatsappOptIn = value; }
    }
}
