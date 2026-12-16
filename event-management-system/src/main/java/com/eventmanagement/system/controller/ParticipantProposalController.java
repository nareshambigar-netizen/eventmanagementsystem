package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.EventRequest;
import com.eventmanagement.system.dto.EventResponse;
import com.eventmanagement.system.service.EventService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/participant/event-proposals")
public class ParticipantProposalController {
    private final EventService events;
    public ParticipantProposalController(EventService events) { this.events = events; }

    @GetMapping
    public List<EventResponse> mine(Authentication auth) { return events.getMyParticipantProposals(auth.getName()); }

    @PostMapping
    public EventResponse submit(@RequestBody ProposalRequest request, Authentication auth) {
        return events.createParticipantProposal(request.getEvent(), request.getCollegeId(), request.getDepartment(), auth.getName());
    }

    public static class ProposalRequest {
        private EventRequest event;
        private Long collegeId;
        private String department;
        public EventRequest getEvent() { return event; }
        public void setEvent(EventRequest event) { this.event = event; }
        public Long getCollegeId() { return collegeId; }
        public void setCollegeId(Long collegeId) { this.collegeId = collegeId; }
        public String getDepartment() { return department; }
        public void setDepartment(String department) { this.department = department; }
    }
}
