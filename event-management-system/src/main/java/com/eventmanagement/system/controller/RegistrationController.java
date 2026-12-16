package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.EventAvailabilityResponse;
import com.eventmanagement.system.dto.RegistrationResponse;
import com.eventmanagement.system.service.RegistrationService;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(
            RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    // Register for an event
    @PostMapping("/api/participant/registrations")
    public RegistrationResponse registerForEvent(
            @RequestBody RegistrationRequest request,
            Authentication authentication) {

        return registrationService.registerForEvent(
                request.getEventId(),
                request.getIsGroupRegistration(),
                request.getTeamName(),
                request.getTeamSize(),
                request.getTeamMembers(),
                authentication.getName()
        );
    }

    // View the logged-in participant's registrations
    @GetMapping("/api/participant/registrations/my")
    public List<RegistrationResponse> getMyRegistrations(
            Authentication authentication) {

        return registrationService.getMyRegistrations(
                authentication.getName()
        );
    }

    // Cancel a registration
    @DeleteMapping("/api/participant/registrations/{registrationId}")
    public RegistrationResponse cancelRegistration(
            @PathVariable("registrationId") Long registrationId,
            Authentication authentication) {

        return registrationService.cancelRegistration(
                registrationId,
                authentication.getName()
        );
    }

    // Check event seat availability
    @GetMapping("/api/participant/registrations/event/{eventId}/availability")
    public EventAvailabilityResponse getEventAvailability(
            @PathVariable("eventId") Long eventId) {

        return registrationService.getEventAvailability(eventId);
    }

    // Get scannable entry pass QR code for a confirmed registration
    @GetMapping("/api/participant/registrations/{registrationId}/ticket-qr")
    public java.util.Map<String, Object> getTicketQr(
            @PathVariable("registrationId") Long registrationId,
            Authentication authentication) {

        return registrationService.getTicketQr(registrationId, authentication.getName());
    }

    // Send / Resend registration and ticket receipt to user's email
    @PostMapping("/api/participant/registrations/{registrationId}/email-receipt")
    public java.util.Map<String, String> emailReceipt(
            @PathVariable("registrationId") Long registrationId,
            Authentication authentication) {

        registrationService.emailRegistrationReceipt(registrationId, authentication.getName());
        return java.util.Map.of("message", "Official receipt and entry pass have been emailed to your registered address.");
    }

    // Admin view of all registrations
    @GetMapping("/api/admin/registrations")
    public List<RegistrationResponse> getAllRegistrations() {
        return registrationService.getAllRegistrations();
    }

    @PostMapping("/api/admin/registrations/check-in")
    public RegistrationResponse checkIn(@RequestBody java.util.Map<String, String> body) {
        return registrationService.checkIn(body.get("ticketCode"));
    }

    @PostMapping("/api/admin/registrations/{registrationId}/revoke")
    public RegistrationResponse revoke(@PathVariable Long registrationId) {
        return registrationService.revokeTicket(registrationId);
    }

    @PostMapping("/api/admin/registrations/{registrationId}/cancel")
    public RegistrationResponse cancelRegistration(@PathVariable Long registrationId) {
        return registrationService.cancelByAdmin(registrationId);
    }

    // Request body for event registration
    public static class RegistrationRequest {

        private Long eventId;
        private Boolean isGroupRegistration = false;
        private String teamName;
        private Integer teamSize = 1;
        private String teamMembers;

        public Long getEventId() {
            return eventId;
        }

        public void setEventId(Long eventId) {
            this.eventId = eventId;
        }

        public Boolean getIsGroupRegistration() {
            return isGroupRegistration;
        }

        public void setIsGroupRegistration(Boolean isGroupRegistration) {
            this.isGroupRegistration = isGroupRegistration;
        }

        public String getTeamName() {
            return teamName;
        }

        public void setTeamName(String teamName) {
            this.teamName = teamName;
        }

        public Integer getTeamSize() {
            return teamSize;
        }

        public void setTeamSize(Integer teamSize) {
            this.teamSize = teamSize;
        }

        public String getTeamMembers() {
            return teamMembers;
        }

        public void setTeamMembers(String teamMembers) {
            this.teamMembers = teamMembers;
        }
    }
}
