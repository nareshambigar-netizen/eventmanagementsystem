package com.eventmanagement.system.controller;

import com.eventmanagement.system.service.EventCollabService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/collab/events/{eventId}")
public class EventCollabController {

    private final EventCollabService collabService;

    public EventCollabController(EventCollabService collabService) {
        this.collabService = collabService;
    }

    @GetMapping
    public Map<String, Object> getWorkspace(@PathVariable Long eventId, Authentication auth) {
        return collabService.getWorkspace(eventId, auth.getName());
    }

    @PostMapping("/posts")
    public Map<String, Object> createPost(
            @PathVariable Long eventId,
            @RequestBody EventCollabService.PostRequest request,
            Authentication auth) {
        return collabService.createPost(eventId, auth.getName(), request);
    }

    @PostMapping("/posts/{postId}/upvote")
    public Map<String, Object> upvote(
            @PathVariable Long eventId,
            @PathVariable Long postId,
            Authentication auth) {
        return collabService.upvotePost(eventId, postId, auth.getName());
    }

    @PostMapping("/posts/{postId}/answer")
    public Map<String, Object> answer(
            @PathVariable Long eventId,
            @PathVariable Long postId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        return collabService.answerPost(eventId, postId, auth.getName(), body != null ? body.get("answer") : null);
    }

    @PostMapping("/broadcast")
    public Map<String, Object> broadcast(
            @PathVariable Long eventId,
            @RequestBody Map<String, String> body,
            Authentication auth) {
        return collabService.broadcastToParticipants(eventId, auth.getName(), body.get("title"), body.get("message"));
    }

    @PostMapping("/team-reminders")
    public Map<String, Object> sendTeamReminders(@PathVariable Long eventId, Authentication auth) {
        return collabService.sendTeamReminders(eventId, auth.getName());
    }

    @PostMapping("/polls")
    public Map<String, Object> createPoll(
            @PathVariable Long eventId,
            @RequestBody EventCollabService.PollRequest request,
            Authentication auth) {
        return collabService.createPoll(eventId, auth.getName(), request);
    }

    @PostMapping("/polls/{pollId}/vote")
    public Map<String, Object> votePoll(
            @PathVariable Long eventId,
            @PathVariable Long pollId,
            @RequestBody Map<String, Integer> body,
            Authentication auth) {
        Integer optionIndex = body.get("optionIndex");
        if (optionIndex == null) throw new IllegalArgumentException("optionIndex is required");
        return collabService.votePoll(eventId, pollId, auth.getName(), optionIndex);
    }

    @PostMapping("/documents")
    public Map<String, Object> addDocument(
            @PathVariable Long eventId,
            @RequestBody EventCollabService.DocumentRequest request,
            Authentication auth) {
        return collabService.addDocument(eventId, auth.getName(), request);
    }

    @DeleteMapping("/documents/{docId}")
    public void deleteDocument(
            @PathVariable Long eventId,
            @PathVariable Long docId,
            Authentication auth) {
        collabService.deleteDocument(eventId, docId, auth.getName());
    }

    @PostMapping("/community-group")
    public Map<String, Object> joinOrCreateCommunityGroup(@PathVariable Long eventId, Authentication auth) {
        return collabService.joinOrCreateCommunityGroup(eventId, auth.getName());
    }
}
