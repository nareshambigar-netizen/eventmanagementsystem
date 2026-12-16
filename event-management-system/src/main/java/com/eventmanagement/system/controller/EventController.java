package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.EventRequest;
import com.eventmanagement.system.dto.EventResponse;
import com.eventmanagement.system.service.EventService;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    // Create a new event
    @PostMapping
    public EventResponse createEvent(
            @RequestBody EventRequest request,
            Authentication authentication) {

        return eventService.createEvent(
                request,
                authentication.getName()
        );
    }

    // Get all events visible to this administrator
    @GetMapping("/all")
    public List<EventResponse> getAllEvents(Authentication authentication) {
        return eventService.getSystemAdminEvents(authentication != null ? authentication.getName() : null);
    }

    // Get an event by ID
    @GetMapping("/{eventId}")
    public EventResponse getEventById(
            @PathVariable("eventId") Long eventId) {

        return eventService.getEventById(eventId);
    }

    // Update an existing event
    @PutMapping("/{eventId}")
    public EventResponse updateEvent(
            @PathVariable("eventId") Long eventId,
            @RequestBody EventRequest request) {

        return eventService.updateEvent(eventId, request);
    }

    // Cancel an event
    @PutMapping("/{eventId}/cancel")
    public EventResponse cancelEvent(
            @PathVariable("eventId") Long eventId,
            @RequestBody(required = false) ReviewRequest cancelRequest) {

        String reason = (cancelRequest != null && cancelRequest.getReason() != null)
                ? cancelRequest.getReason()
                : "Cancelled by administrator";
        return eventService.cancelEvent(eventId, reason);
    }

    @PutMapping("/{eventId}/status")
    public EventResponse setStatus(@PathVariable Long eventId, @RequestBody java.util.Map<String, String> body) {
        return eventService.setAdminStatus(eventId, body.get("status"));
    }

    @PostMapping("/{eventId}/approve")
    public EventResponse approve(@PathVariable Long eventId, Authentication authentication) {
        return eventService.reviewEvent(eventId, true, null, authentication != null ? authentication.getName() : null);
    }

    @PostMapping("/{eventId}/reject")
    public EventResponse reject(@PathVariable Long eventId, @RequestBody ReviewRequest request, Authentication authentication) {
        return eventService.reviewEvent(eventId, false, request.getReason(), authentication != null ? authentication.getName() : null);
    }

    public static class ReviewRequest {
        private String reason;
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }
}
