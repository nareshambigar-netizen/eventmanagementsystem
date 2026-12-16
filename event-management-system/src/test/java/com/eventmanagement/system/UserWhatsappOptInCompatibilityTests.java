package com.eventmanagement.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.repository.UserRepository;
import com.eventmanagement.system.service.LegacyRoleMigration;
import com.eventmanagement.system.service.UserService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@SpringBootTest
class UserWhatsappOptInCompatibilityTests {
    private static final String PASSWORD = "correct-horse-battery";
    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    @Autowired private UserRepository users;
    @Autowired private UserService userService;
    @Autowired private LegacyRoleMigration legacyRoleMigration;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;

    @Test
    void existingFalseConsentLoadsAndCanLogIn() {
        User saved = save("whatsapp-false", false);

        User loaded = userService.loginUser(saved.getEmail(), PASSWORD);

        assertFalse(loaded.isWhatsappOptIn());
    }

    @Test
    void existingTrueConsentIsPreservedAndCanLogIn() {
        User saved = save("whatsapp-true", true);

        User loaded = userService.loginUser(saved.getEmail(), PASSWORD);

        assertTrue(loaded.isWhatsappOptIn());
    }

    @Test
    void legacyNullConsentIsBackfilledToFalseWithoutLosingLogin() {
        User saved = save("whatsapp-legacy-null", false);

        // Simulate the old nullable MySQL schema while keeping all user data intact.
        jdbc.execute("ALTER TABLE users ALTER COLUMN whatsapp_opt_in DROP NOT NULL");
        jdbc.update("UPDATE users SET whatsapp_opt_in = NULL WHERE user_id = ?", saved.getUserId());
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE user_id = ? AND whatsapp_opt_in IS NULL",
                Integer.class, saved.getUserId()));

        // This is the data repair statement from the manual MySQL migration.
        jdbc.update("UPDATE users SET whatsapp_opt_in = 0 WHERE whatsapp_opt_in IS NULL");
        entityManager.clear();

        User loaded = userService.loginUser(saved.getEmail(), PASSWORD);
        assertFalse(loaded.isWhatsappOptIn());
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE user_id = ? AND whatsapp_opt_in IS NULL",
                Integer.class, saved.getUserId()));
    }

    @Test
    void newUserWithoutConsentInputDefaultsToFalse() {
        User user = new User();
        user.setName("new user");
        user.setEmail(uniqueEmail("whatsapp-new"));
        user.setMobile(uniqueMobile());
        user.setPassword(PASSWORD_ENCODER.encode(PASSWORD));
        user.setRole("STUDENT");

        User saved = users.saveAndFlush(user);
        entityManager.clear();

        User loaded = userService.loginUser(saved.getEmail(), PASSWORD);
        assertFalse(loaded.isWhatsappOptIn());
    }

    @Test
    void startupMigrationBackfillsNullWhatsappOptIn() throws Exception {
        User saved = save("whatsapp-startup-null", false);
        jdbc.execute("ALTER TABLE users ALTER COLUMN whatsapp_opt_in DROP NOT NULL");
        jdbc.update("UPDATE users SET whatsapp_opt_in = NULL WHERE user_id = ?", saved.getUserId());

        legacyRoleMigration.run();
        entityManager.clear();

        User loaded = userService.loginUser(saved.getEmail(), PASSWORD);
        assertFalse(loaded.isWhatsappOptIn());
    }

    private User save(String prefix, boolean consent) {
        User user = new User();
        user.setName(prefix);
        user.setEmail(uniqueEmail(prefix));
        user.setMobile(uniqueMobile());
        user.setPassword(PASSWORD_ENCODER.encode(PASSWORD));
        user.setRole("STUDENT");
        user.setWhatsappOptIn(consent);
        return users.saveAndFlush(user);
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "+" + System.nanoTime() + "@example.com";
    }

    private static String uniqueMobile() {
        return "9" + String.format("%09d", Math.floorMod(System.nanoTime(), 1_000_000_000L));
    }
}
