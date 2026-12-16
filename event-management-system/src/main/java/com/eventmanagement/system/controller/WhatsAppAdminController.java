package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.WhatsAppMessageResponse;
import com.eventmanagement.system.service.WhatsAppWebhookService;
import com.eventmanagement.system.service.AuthRateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/whatsapp/messages")
public class WhatsAppAdminController {
    private final WhatsAppWebhookService service;
    private final AuthRateLimitService rateLimits;
    public WhatsAppAdminController(WhatsAppWebhookService service, AuthRateLimitService rateLimits) { this.service = service; this.rateLimits = rateLimits; }

    @GetMapping
    public List<WhatsAppMessageResponse> latest() { return service.latest(); }

    @PostMapping("/send")
    public Map<String, String> send(@RequestBody SendTemplateRequest request, Authentication authentication, HttpServletRequest servletRequest) {
        rateLimits.assertAllowed("whatsapp-template-send", authentication.getName(), servletRequest.getRemoteAddr(), 20, Duration.ofHours(1));
        try {
            String id = service.sendApprovedEventTemplate(request.userId(), request.title(), request.message());
            return Map.of("providerMessageId", id, "status", "accepted");
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        }
    }

    public record SendTemplateRequest(Long userId, String title, String message) {}
}
