package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.EventResponse;
import com.eventmanagement.system.dto.EventRequest;
import com.eventmanagement.system.service.EventService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/college-admin/events")
public class CollegeAdminController {
    private final EventService events;
    public CollegeAdminController(EventService events) { this.events = events; }
    @GetMapping("/pending")
    public List<EventResponse> pending(Authentication auth) { return events.getScopedPendingEvents(auth.getName()); }
    @PostMapping("/proposals")
    public EventResponse propose(@RequestBody EventRequest request, Authentication auth) { return events.createCollegeAdminProposal(request, auth.getName()); }
    @GetMapping("/proposals")
    public List<EventResponse> mine(Authentication auth) { return events.getMyParticipantProposals(auth.getName()); }
    @PostMapping("/{eventId}/approve")
    public EventResponse approve(@PathVariable Long eventId, Authentication auth) { return events.reviewScopedEvent(eventId, true, null, auth.getName()); }
    @PostMapping("/{eventId}/reject")
    public EventResponse reject(@PathVariable Long eventId, @RequestBody EventController.ReviewRequest body, Authentication auth) { return events.reviewScopedEvent(eventId, false, body.getReason(), auth.getName()); }
}
