package com.eventmanagement.system.controller;

import com.eventmanagement.system.service.ElevenLabsVoiceService;
import com.eventmanagement.system.service.AuthRateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.Map;
import java.time.Duration;

@RestController
@RequestMapping("/api/ai")
public class ElevenLabsVoiceController {
    private final ElevenLabsVoiceService voiceService;
    private final AuthRateLimitService rateLimits;

    public ElevenLabsVoiceController(ElevenLabsVoiceService voiceService, AuthRateLimitService rateLimits) {
        this.voiceService = voiceService;
        this.rateLimits = rateLimits;
    }

    @PostMapping(value = "/voice", produces = "audio/mpeg")
    public ResponseEntity<byte[]> speak(@RequestBody Map<String, String> request, Authentication authentication, HttpServletRequest servletRequest) {
        String text = request == null ? null : request.get("text");
        if (text == null || text.isBlank() || text.length() > 800) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Voice text must contain 1 to 800 characters");
        rateLimits.assertAllowed("elevenlabs-voice", authentication.getName(), servletRequest.getRemoteAddr(), 12, Duration.ofHours(1));
        try {
            byte[] audio = voiceService.synthesize(text);
            return ResponseEntity.ok().contentType(MediaType.parseMediaType("audio/mpeg"))
                    .header(HttpHeaders.CACHE_CONTROL, "no-store").body(audio);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        }
    }
}
