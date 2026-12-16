package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.EventRequest;
import com.eventmanagement.system.dto.EventResponse;
import com.eventmanagement.system.service.EventService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/organizer/events")
public class OrganizerEventController {
    private final EventService eventService;
    public OrganizerEventController(EventService eventService) { this.eventService = eventService; }

    @GetMapping
    public List<EventResponse> mine(Authentication auth) { return eventService.getOrganizerEvents(auth.getName()); }

    @PostMapping
    public EventResponse create(@RequestBody EventRequest request, Authentication auth) {
        return eventService.createOrganizerEvent(request, auth.getName());
    }

    @PutMapping("/{eventId}")
    public EventResponse update(@PathVariable Long eventId, @RequestBody EventRequest request, Authentication auth) {
        return eventService.updateOrganizerEvent(eventId, request, auth.getName());
    }

    @PutMapping("/{eventId}/cancel")
    public EventResponse cancel(@PathVariable Long eventId, @RequestBody(required = false) java.util.Map<String, String> body, Authentication auth) {
        String reason = body != null ? body.get("reason") : "Cancelled by organizer";
        return eventService.cancelOrganizerEvent(eventId, auth.getName(), reason);
    }
}
