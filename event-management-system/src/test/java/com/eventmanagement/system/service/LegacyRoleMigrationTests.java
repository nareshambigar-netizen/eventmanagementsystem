package com.eventmanagement.system.service;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LegacyRoleMigrationTests {
    @Test
    void migratesLegacyRoleNamesAndKeepsCollegeAdminScope() {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:role-migration;DB_CLOSE_DELAY=-1");
        JdbcTemplate jdbc = new JdbcTemplate(source);
        jdbc.execute("CREATE TABLE users (user_id BIGINT PRIMARY KEY, role VARCHAR(40), admin_scope VARCHAR(40), admin_application_status VARCHAR(40), account_status VARCHAR(40))");
        jdbc.update("INSERT INTO users VALUES (1,'ADMIN',NULL,NULL,'APPROVED')");
        jdbc.update("INSERT INTO users VALUES (2,'COLLEGE_ADMIN',NULL,NULL,'APPROVED')");
        jdbc.update("INSERT INTO users VALUES (3,'COLLEGE_ADMIN_PENDING',NULL,NULL,'PENDING')");
        jdbc.update("INSERT INTO users VALUES (4,'ORGANIZER',NULL,NULL,'APPROVED')");
        jdbc.update("INSERT INTO users VALUES (5,'PARTICIPANT',NULL,NULL,'REJECTED')");
        jdbc.update("INSERT INTO users VALUES (6,'COLLEGE_ADMIN_PENDING',NULL,NULL,'BLOCKED')");

        new LegacyRoleMigration(jdbc).run();

        assertEquals("ADMIN/PLATFORM/NONE/APPROVED", row(jdbc, 1));
        assertEquals("ADMIN/COLLEGE/APPROVED/APPROVED", row(jdbc, 2));
        assertEquals("STUDENT/NONE/PENDING/APPROVED", row(jdbc, 3));
        assertEquals("STUDENT/NONE/NONE/APPROVED", row(jdbc, 4));
        assertEquals("STUDENT/NONE/REJECTED/APPROVED", row(jdbc, 5));
        assertEquals("STUDENT/NONE/PENDING/BLOCKED", row(jdbc, 6));
        assertEquals("6", jdbc.queryForObject("SELECT CAST(COUNT(*) AS VARCHAR) FROM users", String.class));
    }

    private static String row(JdbcTemplate jdbc, long id) {
        return jdbc.queryForObject("SELECT role || '/' || admin_scope || '/' || admin_application_status || '/' || account_status FROM users WHERE user_id=?", String.class, id);
    }
}
