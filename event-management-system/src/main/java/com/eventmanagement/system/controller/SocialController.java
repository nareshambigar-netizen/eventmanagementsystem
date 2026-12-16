package com.eventmanagement.system.controller;

import com.eventmanagement.system.service.SocialService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/social")
public class SocialController {

    private final SocialService socialService;

    public SocialController(SocialService socialService) {
        this.socialService = socialService;
    }

    @PutMapping("/username")
    public Map<String, Object> updateUsername(@RequestBody Map<String, String> body, Authentication auth) {
        return socialService.updateUsername(auth.getName(), body.get("username"));
    }

    @GetMapping("/profiles/search")
    public List<Map<String, Object>> searchProfiles(
            @RequestParam(required = false) String q,
            Authentication auth) {
        return socialService.searchProfiles(q, auth.getName());
    }

    @GetMapping("/profiles/{userId}")
    public Map<String, Object> getProfile(@PathVariable Long userId, Authentication auth) {
        return socialService.getProfile(userId, auth.getName());
    }

    @PostMapping("/follows/{userId}")
    public Map<String, Object> follow(@PathVariable Long userId, Authentication auth) {
        return socialService.followUser(userId, auth.getName());
    }

    @DeleteMapping("/follows/{userId}")
    public Map<String, Object> unfollow(@PathVariable Long userId, Authentication auth) {
        return socialService.unfollowUser(userId, auth.getName());
    }

    @GetMapping("/follow-requests")
    public List<Map<String, Object>> incomingFollowRequests(Authentication auth) {
        return socialService.getIncomingFollowRequests(auth.getName());
    }

    @PostMapping("/follow-requests/{followId}/accept")
    public Map<String, Object> acceptFollowRequest(@PathVariable Long followId, Authentication auth) {
        return socialService.acceptFollowRequest(followId, auth.getName());
    }

    @PostMapping("/follow-requests/{followId}/reject")
    public Map<String, String> rejectFollowRequest(@PathVariable Long followId, Authentication auth) {
        socialService.rejectFollowRequest(followId, auth.getName());
        return Map.of("message", "Follow request declined");
    }

    @GetMapping("/profiles/{userId}/followers")
    public List<Map<String, Object>> followers(@PathVariable Long userId, Authentication auth) {
        return socialService.getFollowers(userId, auth.getName());
    }

    @GetMapping("/profiles/{userId}/following")
    public List<Map<String, Object>> following(@PathVariable Long userId, Authentication auth) {
        return socialService.getFollowing(userId, auth.getName());
    }

    @GetMapping("/feed")
    public Map<String, Object> getFeed(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(required = false) Long eventId,
            @RequestParam(defaultValue = "false") boolean savedOnly,
            Authentication auth) {
        return socialService.getFeed(auth.getName(), page, size, eventId, savedOnly);
    }

    @PostMapping("/posts")
    public Map<String, Object> createPost(@RequestBody CreatePostRequest body, Authentication auth) {
        return socialService.createPost(auth.getName(), body.content(), body.mediaUrl(), body.mediaType(), body.eventId());
    }

    @DeleteMapping("/posts/{postId}")
    public Map<String, String> deletePost(@PathVariable Long postId, Authentication auth) {
        socialService.deletePost(postId, auth.getName());
        return Map.of("message", "Post deleted");
    }

    @PostMapping("/posts/{postId}/like")
    public Map<String, Object> toggleLike(@PathVariable Long postId, Authentication auth) {
        return socialService.toggleLike(postId, auth.getName());
    }

    @PostMapping("/posts/{postId}/save")
    public Map<String, Object> toggleSave(@PathVariable Long postId, Authentication auth) {
        return socialService.toggleSave(postId, auth.getName());
    }

    @GetMapping("/posts/{postId}/comments")
    public List<Map<String, Object>> comments(@PathVariable Long postId, Authentication auth) {
        return socialService.getComments(postId, auth.getName());
    }

    @PostMapping("/posts/{postId}/comments")
    public Map<String, Object> addComment(
            @PathVariable Long postId,
            @RequestBody Map<String, String> body,
            Authentication auth) {
        return socialService.addComment(postId, auth.getName(), body.get("content"));
    }

    @GetMapping("/conversations")
    public List<Map<String, Object>> conversations(Authentication auth) {
        return socialService.getMyConversations(auth.getName());
    }

    @PostMapping("/conversations/direct")
    public Map<String, Object> startDirect(@RequestBody Map<String, Long> body, Authentication auth) {
        return socialService.getOrCreateDirectConversation(auth.getName(), body.get("targetUserId"));
    }

    @PostMapping("/conversations/group")
    public Map<String, Object> createGroup(@RequestBody CreateGroupRequest body, Authentication auth) {
        return socialService.createGroupConversation(auth.getName(), body.title(), body.memberIds(), body.eventId());
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public List<Map<String, Object>> messages(
            @PathVariable Long conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size,
            Authentication auth) {
        return socialService.getMessages(conversationId, auth.getName(), page, size);
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public Map<String, Object> sendMessage(
            @PathVariable Long conversationId,
            @RequestBody Map<String, String> body,
            Authentication auth) {
        return socialService.sendMessage(conversationId, auth.getName(), body.get("content"), body.get("mediaUrl"));
    }

    public record CreatePostRequest(String content, String mediaUrl, String mediaType, Long eventId) {}
    public record CreateGroupRequest(String title, List<Long> memberIds, Long eventId) {}
}
