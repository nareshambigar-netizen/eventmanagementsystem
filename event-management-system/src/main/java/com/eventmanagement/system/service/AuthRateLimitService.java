package com.eventmanagement.system.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Process-local short-window throttling for public authentication endpoints. */
@Service
public class AuthRateLimitService {
    private static final Logger logger = LoggerFactory.getLogger(AuthRateLimitService.class);
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, LockoutState> lockouts = new ConcurrentHashMap<>();

    public void assertNotLockedOut(String email, String clientAddress) {
        String key = digest((email == null ? "" : email.trim().toLowerCase()) + "|" + (clientAddress == null ? "unknown" : clientAddress));
        LockoutState state = lockouts.get(key);
        if (state != null && state.lockedUntil != null && Instant.now().isBefore(state.lockedUntil)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Account temporarily locked due to suspicious login attempts. Try again in 15 minutes.");
        }
    }

    public void recordLoginFailure(String email, String clientAddress) {
        String key = digest((email == null ? "" : email.trim().toLowerCase()) + "|" + (clientAddress == null ? "unknown" : clientAddress));
        LockoutState state = lockouts.computeIfAbsent(key, ignored -> new LockoutState());
        synchronized (state) {
            state.failures++;
            if (state.failures >= 5) {
                state.lockedUntil = Instant.now().plus(Duration.ofMinutes(15));
                logger.warn("[SECURITY] Suspicious activity: {} consecutive failed login attempts for email={} ip={}",
                        state.failures, email, clientAddress);
            }
        }
    }

    public void clearLoginFailures(String email, String clientAddress) {
        String key = digest((email == null ? "" : email.trim().toLowerCase()) + "|" + (clientAddress == null ? "unknown" : clientAddress));
        lockouts.remove(key);
    }

    public void assertAllowed(String operation, String email, String clientAddress, int limit, Duration period) {
        Instant now = Instant.now();
        String emailKey = digest(email == null ? "" : email.trim().toLowerCase());
        String addressKey = digest(clientAddress == null ? "unknown" : clientAddress);
        if (!consume(operation + ":ip:" + addressKey, now, limit, period)
                || !consume(operation + ":email:" + emailKey, now, limit, period)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Wait before trying again.");
        }
    }

    @Scheduled(fixedDelayString = "${app.security.rate-limit-cleanup-ms:300000}")
    void removeExpiredWindows() {
        Instant cutoff = Instant.now().minus(Duration.ofMinutes(30));
        windows.entrySet().removeIf(entry -> entry.getValue().lastSeen.isBefore(cutoff));
        lockouts.entrySet().removeIf(entry -> entry.getValue().lockedUntil != null && entry.getValue().lockedUntil.isBefore(Instant.now()));
    }

    private boolean consume(String key, Instant now, int limit, Duration period) {
        Window window = windows.computeIfAbsent(key, ignored -> new Window());
        synchronized (window) {
            Instant earliest = now.minus(period);
            while (!window.hits.isEmpty() && window.hits.peekFirst().isBefore(earliest)) window.hits.removeFirst();
            window.lastSeen = now;
            if (window.hits.size() >= limit) return false;
            window.hits.addLast(now);
            return true;
        }
    }

    private String digest(String value) {
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Authentication request throttling is unavailable", ex);
        }
    }

    private static final class Window {
        private final ArrayDeque<Instant> hits = new ArrayDeque<>();
        private volatile Instant lastSeen = Instant.now();
    }

    private static final class LockoutState {
        private int failures = 0;
        private volatile Instant lockedUntil;
    }
}
