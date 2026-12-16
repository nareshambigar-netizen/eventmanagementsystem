package com.eventmanagement.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.repository.UserRepository;
import com.eventmanagement.system.service.PasswordResetAttemptException;
import com.eventmanagement.system.service.UserService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@SpringBootTest
class PasswordResetAttemptTests {
    @Autowired private UserRepository users;
    @Autowired private UserService userService;

    @Test
    void failedResetCodeAttemptsArePersisted() {
        User user = new User();
        user.setName("Reset test");
        user.setEmail("reset-attempt@example.com");
        user.setMobile("9000000011");
        user.setPassword(new BCryptPasswordEncoder().encode("old-password"));
        user.setRole("PARTICIPANT");
        user.setResetToken(new BCryptPasswordEncoder().encode("123456"));
        user.setResetTokenExpiry(LocalDateTime.now().plusMinutes(15));
        users.saveAndFlush(user);

        assertThrows(PasswordResetAttemptException.class,
                () -> userService.resetPassword(user.getEmail(), "000000", "new-password"));
        assertEquals(1, users.findByEmail(user.getEmail()).orElseThrow().getResetAttemptCount());
    }
}
