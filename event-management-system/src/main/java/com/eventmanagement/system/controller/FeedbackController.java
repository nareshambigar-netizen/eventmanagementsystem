package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.FeedbackRequest;
import com.eventmanagement.system.dto.FeedbackResponse;
import com.eventmanagement.system.service.FeedbackService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping
    public FeedbackResponse submitFeedback(@RequestBody FeedbackRequest request, Authentication auth) {
        return feedbackService.submitFeedback(request, auth.getName());
    }

    @GetMapping("/event/{eventId}")
    public List<FeedbackResponse> getEventFeedback(@PathVariable Long eventId) {
        return feedbackService.getEventFeedback(eventId);
    }

    @GetMapping("/admin/all")
    public List<FeedbackResponse> getAllFeedback() {
        return feedbackService.getAllFeedback();
    }
}
