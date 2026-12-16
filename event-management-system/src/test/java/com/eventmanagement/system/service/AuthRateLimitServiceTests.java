package com.eventmanagement.system.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class AuthRateLimitServiceTests {
    @Test
    void throttlesRecoveryRequestsByEmailAndClientAddress() {
        AuthRateLimitService service = new AuthRateLimitService();
        for (int i = 0; i < 3; i++) {
            assertDoesNotThrow(() -> service.assertAllowed("forgot", "user@example.com", "127.0.0.1", 3, Duration.ofMinutes(15)));
        }
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.assertAllowed("forgot", "user@example.com", "127.0.0.1", 3, Duration.ofMinutes(15)));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, error.getStatusCode());
    }
}
