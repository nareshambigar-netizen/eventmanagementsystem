package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.YouTubeVideoResponse;
import com.eventmanagement.system.service.AuthRateLimitService;
import com.eventmanagement.system.service.YouTubeSearchService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/youtube")
public class YouTubeController {
    private final YouTubeSearchService searchService;
    private final AuthRateLimitService rateLimits;

    public YouTubeController(YouTubeSearchService searchService, AuthRateLimitService rateLimits) {
        this.searchService = searchService;
        this.rateLimits = rateLimits;
    }

    @GetMapping("/search")
    public List<YouTubeVideoResponse> search(@RequestParam String q, Authentication authentication, HttpServletRequest request) {
        if (q == null || q.trim().length() < 3 || q.trim().length() > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search text must contain 3 to 100 characters");
        rateLimits.assertAllowed("youtube-search", authentication.getName(), request.getRemoteAddr(), 30, Duration.ofHours(1));
        try {
            return searchService.search(q);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        }
    }
}
