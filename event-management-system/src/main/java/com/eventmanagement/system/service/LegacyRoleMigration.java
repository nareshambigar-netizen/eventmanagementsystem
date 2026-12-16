package com.eventmanagement.system.service;

import org.springframework.boot.CommandLineRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Idempotently migrates legacy roles and null primitive columns without changing user or event IDs. */
@Component
public class LegacyRoleMigration implements CommandLineRunner {
    private final JdbcTemplate jdbc;

    public LegacyRoleMigration(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    @Transactional
    public void run(String... args) {
        jdbc.update("UPDATE users SET admin_scope='PLATFORM' WHERE UPPER(role)='ADMIN' AND (admin_scope IS NULL OR admin_scope='NONE')");
        jdbc.update("UPDATE users SET role='ADMIN', admin_scope='COLLEGE', admin_application_status='APPROVED' WHERE UPPER(role)='COLLEGE_ADMIN'");
        jdbc.update("UPDATE users SET role='STUDENT', admin_scope='NONE', admin_application_status='PENDING', account_status=CASE WHEN UPPER(account_status)='PENDING' THEN 'APPROVED' ELSE account_status END WHERE UPPER(role)='COLLEGE_ADMIN_PENDING'");
        jdbc.update("UPDATE users SET role='STUDENT', admin_scope='NONE', admin_application_status=CASE WHEN UPPER(account_status)='REJECTED' THEN 'REJECTED' ELSE 'NONE' END, account_status=CASE WHEN UPPER(account_status)='REJECTED' THEN 'APPROVED' ELSE account_status END WHERE UPPER(role) IN ('PARTICIPANT','ORGANIZER')");
        jdbc.update("UPDATE users SET admin_scope=CASE WHEN UPPER(role)='ADMIN' THEN 'PLATFORM' ELSE 'NONE' END WHERE admin_scope IS NULL");
        jdbc.update("UPDATE users SET admin_application_status='NONE' WHERE admin_application_status IS NULL");
        backfillNullZero("users", "whatsapp_opt_in");
        backfillNullZero("users", "reset_attempt_count");
        backfillNullZero("email_delivery", "attempts");
        backfillNullZero("media_asset", "bytes");
        try {
            jdbc.update("UPDATE user_follow SET status='ACCEPTED' WHERE status IS NULL");
        } catch (DataAccessException ignored) {
        }
        try {
            jdbc.execute("ALTER TABLE email_delivery MODIFY COLUMN body LONGTEXT NOT NULL");
        } catch (DataAccessException ignored) {
        }
        try {
            jdbc.execute("ALTER TABLE notification MODIFY COLUMN event_id BIGINT NULL");
        } catch (DataAccessException ignored) {
        }
        seedDefaultCategories();
    }

    private void seedDefaultCategories() {
        String[][] defaults = {
                {"Technical", "Coding, AI, robotics, and engineering events"},
                {"Workshop", "Hands-on skill-building labs and bootcamps"},
                {"Hackathon", "Team-based build sprints and competitions"},
                {"Cultural", "Music, dance, drama, and campus arts"},
                {"Sports", "Tournaments, athletics, and esports"},
                {"Seminar", "Guest talks, panels, and conferences"},
                {"Career & Placement", "Resume reviews, mock interviews, and career fairs"},
                {"Social & Club", "Meetups, volunteering, and club activities"}
        };
        for (String[] row : defaults) {
            try {
                Integer count = jdbc.queryForObject(
                        "SELECT COUNT(*) FROM event_category WHERE LOWER(category_name) = LOWER(?)",
                        Integer.class, row[0]);
                if (count != null && count == 0) {
                    jdbc.update("INSERT INTO event_category (category_name, description) VALUES (?, ?)", row[0], row[1]);
                }
            } catch (DataAccessException ignored) {
            }
        }
    }

    private void backfillNullZero(String table, String column) {
        try {
            jdbc.update("UPDATE " + table + " SET " + column + "=0 WHERE " + column + " IS NULL");
        } catch (DataAccessException ignored) {
            // Optional table or column may not exist in isolated unit-test schemas.
        }
    }
}
