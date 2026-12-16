package com.eventmanagement.system.controller;

import com.eventmanagement.system.service.EmailService;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/email-test")
public class EmailTestController {

    private final EmailService emailService;

    public EmailTestController(EmailService emailService) {
        this.emailService = emailService;
    }

    @PostMapping
    public Map<String, String> sendTestEmail(
            @RequestParam String recipient) {

        emailService.sendEmail(
                recipient,
                "Event Management System - Email Test",
                "Hello!\n\n"
                + "Your Event Management System email service "
                + "is working successfully.\n\n"
                + "This is a test email.");

        return Map.of(
                "message",
                "Test email sent successfully.");
    }
}