package com.eventmanagement.system.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoleAuthorityTests {
    @Test
    void jwtCarriesOnlyAdminOrStudentRoleAndASeparateScopeAuthority() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject("scoped-admin@example.edu")
                .claim("authorities", List.of("ADMIN", "ADMIN_SCOPE_COLLEGE"))
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();

        Set<String> authorities = new SecurityConfig().jwtAuthenticationConverter().convert(jwt)
                .getAuthorities().stream().map(Object::toString).collect(Collectors.toSet());

        assertTrue(authorities.contains("ADMIN"));
        assertTrue(authorities.contains("ADMIN_SCOPE_COLLEGE"));
        assertFalse(authorities.contains("ORGANIZER"));
        assertFalse(authorities.contains("COLLEGE_ADMIN"));
    }
}
