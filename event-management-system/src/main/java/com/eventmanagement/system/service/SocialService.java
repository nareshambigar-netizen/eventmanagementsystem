package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.*;
import com.eventmanagement.system.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class SocialService {

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final UserFollowRepository followRepository;
    private final SocialPostRepository postRepository;
    private final SocialPostLikeRepository likeRepository;
    private final SocialPostCommentRepository commentRepository;
    private final SocialSavedPostRepository savedPostRepository;
    private final SocialConversationRepository conversationRepository;
    private final SocialConversationMemberRepository memberRepository;
    private final SocialMessageRepository messageRepository;
    private final NotificationService notificationService;
    private final MediaCacheService mediaCacheService;
    private final EmailService emailService;

    public SocialService(
            UserRepository userRepository,
            EventRepository eventRepository,
            UserFollowRepository followRepository,
            SocialPostRepository postRepository,
            SocialPostLikeRepository likeRepository,
            SocialPostCommentRepository commentRepository,
            SocialSavedPostRepository savedPostRepository,
            SocialConversationRepository conversationRepository,
            SocialConversationMemberRepository memberRepository,
            SocialMessageRepository messageRepository,
            NotificationService notificationService,
            MediaCacheService mediaCacheService,
            EmailService emailService) {
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.followRepository = followRepository;
        this.postRepository = postRepository;
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
        this.savedPostRepository = savedPostRepository;
        this.conversationRepository = conversationRepository;
        this.memberRepository = memberRepository;
        this.messageRepository = messageRepository;
        this.notificationService = notificationService;
        this.mediaCacheService = mediaCacheService;
        this.emailService = emailService;
    }

    private User requireUser(String email) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (!isPermittedCommunityUser(user)) {
            throw new AccessDeniedException("Your admin account is awaiting administrator approval before accessing Community.");
        }
        return user;
    }

    private boolean isAdmin(User user) {
        return "ADMIN".equalsIgnoreCase(user.getRole());
    }

    private boolean isPermittedCommunityUser(User user) {
        if ("BLOCKED".equalsIgnoreCase(user.getAccountStatus())) {
            return false;
        }
        if (isAdmin(user)) {
            return "APPROVED".equalsIgnoreCase(user.getAccountStatus())
                    && user.getAdminScope() != null
                    && !"NONE".equalsIgnoreCase(user.getAdminScope());
        }
        return true;
    }

    private void assertCanCommunicate(User viewer, User target) {
        if (!isPermittedCommunityUser(target)) {
            throw new AccessDeniedException("This account is not yet active in Community.");
        }
    }

    // ---- Username, Profiles & Follow Requests ----

    @Transactional
    public Map<String, Object> updateUsername(String viewerEmail, String rawUsername) {
        User viewer = requireUser(viewerEmail);
        if (rawUsername == null || rawUsername.isBlank()) {
            throw new IllegalArgumentException("Username cannot be empty");
        }
        String clean = rawUsername.trim().toLowerCase().replaceFirst("^@", "");
        if (!clean.matches("^[a-z0-9._]{3,30}$")) {
            throw new IllegalArgumentException("Username must be 3-30 characters using lowercase letters, numbers, dots, or underscores.");
        }
        if (!clean.equalsIgnoreCase(viewer.getUsername()) && userRepository.existsByUsernameIgnoreCase(clean)) {
            throw new IllegalArgumentException("That username is already taken.");
        }
        viewer.setUsername(clean);
        userRepository.save(viewer);
        try {
            emailService.sendEmail(
                    viewer.getEmail(),
                    "EventSphere — Username Updated (@" + clean + ")",
                    "Hello " + viewer.getName() + ",\n\nYour EventSphere Community username has been updated to @" + clean + ".\n\nIf you did not make this change, please contact support immediately.\n\n— EventSphere");
        } catch (Exception ignored) {
        }
        return toProfileSummary(viewer, viewer.getUserId());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchProfiles(String query, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        String q = query == null ? "" : query.trim().toLowerCase().replaceFirst("^@", "");
        return userRepository.findAll().stream()
                .filter(this::isPermittedCommunityUser)
                .filter(u -> q.isEmpty()
                        || (u.getUsername() != null && u.getUsername().toLowerCase().contains(q))
                        || (u.getName() != null && u.getName().toLowerCase().contains(q))
                        || (u.getDepartment() != null && u.getDepartment().toLowerCase().contains(q))
                        || (u.getRole() != null && u.getRole().toLowerCase().contains(q))
                        || (u.getCollege() != null && u.getCollege().getCollegeName() != null
                            && u.getCollege().getCollegeName().toLowerCase().contains(q)))
                .limit(60)
                .map(u -> toProfileSummary(u, viewer.getUserId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getProfile(Long userId, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Profile not found"));
        Map<String, Object> profile = new LinkedHashMap<>(toProfileSummary(target, viewer.getUserId()));
        List<Map<String, Object>> posts = postRepository
                .findByAuthor_UserIdOrderByCreatedAtDesc(target.getUserId(), PageRequest.of(0, 24))
                .getContent().stream()
                .map(p -> toPostMap(p, viewer.getUserId()))
                .toList();
        profile.put("posts", posts);
        return profile;
    }

    @Transactional
    public Map<String, Object> followUser(Long targetUserId, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        if (viewer.getUserId().equals(targetUserId)) {
            throw new IllegalArgumentException("You cannot follow yourself");
        }
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        assertCanCommunicate(viewer, target);

        Optional<UserFollow> existing = followRepository.findByFollower_UserIdAndFollowing_UserId(viewer.getUserId(), targetUserId);
        String status;
        if (existing.isPresent()) {
            status = existing.get().getStatus();
        } else {
            UserFollow follow = new UserFollow();
            follow.setFollower(viewer);
            follow.setFollowing(target);
            follow.setStatus("PENDING");
            followRepository.save(follow);
            status = "PENDING";
            String handle = viewer.getUsername() != null ? " (@" + viewer.getUsername() + ")" : "";
            notifySafely(target, null, "FOLLOW_REQUEST", viewer.getName() + handle + " sent you a follow request.");
        }
        return Map.of(
                "following", "ACCEPTED".equalsIgnoreCase(status),
                "followStatus", status,
                "followersCount", followRepository.countByFollowing_UserIdAndStatus(targetUserId, "ACCEPTED")
        );
    }

    @Transactional
    public Map<String, Object> unfollowUser(Long targetUserId, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        followRepository.findByFollower_UserIdAndFollowing_UserId(viewer.getUserId(), targetUserId)
                .ifPresent(followRepository::delete);
        return Map.of(
                "following", false,
                "followStatus", "NONE",
                "followersCount", followRepository.countByFollowing_UserIdAndStatus(targetUserId, "ACCEPTED")
        );
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getIncomingFollowRequests(String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        return followRepository.findByFollowing_UserIdAndStatusOrderByCreatedAtDesc(viewer.getUserId(), "PENDING").stream()
                .map(req -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("followId", req.getId());
                    m.put("createdAt", req.getCreatedAt());
                    m.put("requester", toProfileSummary(req.getFollower(), viewer.getUserId()));
                    return m;
                })
                .toList();
    }

    @Transactional
    public Map<String, Object> acceptFollowRequest(Long followId, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        UserFollow req = followRepository.findById(followId)
                .orElseThrow(() -> new IllegalArgumentException("Follow request not found"));
        if (!req.getFollowing().getUserId().equals(viewer.getUserId())) {
            throw new AccessDeniedException("You cannot accept someone else's follow request");
        }
        req.setStatus("ACCEPTED");
        followRepository.save(req);
        String handle = viewer.getUsername() != null ? " (@" + viewer.getUsername() + ")" : "";
        notifySafely(req.getFollower(), null, "FOLLOW_ACCEPTED", viewer.getName() + handle + " accepted your follow request.");
        return Map.of("accepted", true, "followersCount", followRepository.countByFollowing_UserIdAndStatus(viewer.getUserId(), "ACCEPTED"));
    }

    @Transactional
    public void rejectFollowRequest(Long followId, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        UserFollow req = followRepository.findById(followId)
                .orElseThrow(() -> new IllegalArgumentException("Follow request not found"));
        if (!req.getFollowing().getUserId().equals(viewer.getUserId())) {
            throw new AccessDeniedException("You cannot reject someone else's follow request");
        }
        followRepository.delete(req);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getFollowers(Long userId, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        return followRepository.findByFollowing_UserIdAndStatusOrderByCreatedAtDesc(userId, "ACCEPTED").stream()
                .map(f -> toProfileSummary(f.getFollower(), viewer.getUserId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getFollowing(Long userId, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        return followRepository.findByFollower_UserIdAndStatusOrderByCreatedAtDesc(userId, "ACCEPTED").stream()
                .map(f -> toProfileSummary(f.getFollowing(), viewer.getUserId()))
                .toList();
    }

    // ---- Posts, Feed, Likes, Comments, Saves ----

    @Transactional(readOnly = true)
    public Map<String, Object> getFeed(String viewerEmail, int page, int size, Long eventId, boolean savedOnly) {
        User viewer = requireUser(viewerEmail);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(size, 1), 30));

        List<Map<String, Object>> items;
        long total;
        int totalPages;

        if (savedOnly) {
            Page<SocialSavedPost> savedPage = savedPostRepository.findByUser_UserIdOrderByCreatedAtDesc(viewer.getUserId(), pageable);
            items = savedPage.getContent().stream().map(s -> toPostMap(s.getPost(), viewer.getUserId())).toList();
            total = savedPage.getTotalElements();
            totalPages = savedPage.getTotalPages();
        } else {
            Page<SocialPost> postPage = eventId != null
                    ? postRepository.findByEvent_EventIdOrderByCreatedAtDesc(eventId, pageable)
                    : postRepository.findAllByOrderByCreatedAtDesc(pageable);
            items = postPage.getContent().stream().map(p -> toPostMap(p, viewer.getUserId())).toList();
            total = postPage.getTotalElements();
            totalPages = postPage.getTotalPages();
        }

        if (mediaCacheService != null) {
            List<String> mediaUrls = items.stream()
                    .filter(p -> !"VIDEO".equalsIgnoreCase(String.valueOf(p.get("mediaType"))))
                    .map(p -> p.get("mediaUrl") instanceof String s ? s : null)
                    .filter(u -> u != null && !u.isBlank())
                    .toList();
            mediaCacheService.prefetchUrls(mediaUrls);
        }

        return Map.of("items", items, "page", pageable.getPageNumber(), "totalElements", total, "totalPages", totalPages);
    }

    @Transactional
    public Map<String, Object> createPost(String viewerEmail, String content, String mediaUrl, String mediaType, Long eventId) {
        User author = requireUser(viewerEmail);
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Post content cannot be empty");
        }
        String trimmedContent = content.trim();
        if (trimmedContent.length() > 2000) {
            throw new IllegalArgumentException("Post content must be 2000 characters or less");
        }

        SocialPost post = new SocialPost();
        post.setAuthor(author);
        post.setContent(trimmedContent);

        if (mediaUrl != null && !mediaUrl.isBlank()) {
            String cleanUrl = mediaUrl.trim();
            if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
                throw new IllegalArgumentException("Media URL must be an http(s) URL");
            }
            post.setMediaUrl(cleanUrl);
            String type = mediaType != null ? mediaType.trim().toUpperCase() : "IMAGE";
            post.setMediaType("VIDEO".equals(type) ? "VIDEO" : "IMAGE");
        } else {
            post.setMediaType("NONE");
        }

        if (eventId != null) {
            Event event = eventRepository.findById(eventId)
                    .orElseThrow(() -> new IllegalArgumentException("Tagged event not found"));
            post.setEvent(event);
        }

        SocialPost saved = postRepository.save(post);
        return toPostMap(saved, author.getUserId());
    }

    @Transactional
    public void deletePost(Long postId, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        SocialPost post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found"));
        boolean isOwner = post.getAuthor().getUserId().equals(viewer.getUserId());
        boolean isPlatformAdmin = isAdmin(viewer) && "PLATFORM".equalsIgnoreCase(viewer.getAdminScope());
        if (!isOwner && !isPlatformAdmin) {
            throw new AccessDeniedException("You do not have permission to delete this post");
        }
        likeRepository.deleteByPost_Id(postId);
        commentRepository.deleteByPost_Id(postId);
        savedPostRepository.deleteByPost_Id(postId);
        postRepository.delete(post);
    }

    @Transactional
    public Map<String, Object> toggleLike(Long postId, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        SocialPost post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found"));
        Optional<SocialPostLike> existing = likeRepository.findByPost_IdAndUser_UserId(postId, viewer.getUserId());
        boolean liked;
        if (existing.isPresent()) {
            likeRepository.delete(existing.get());
            liked = false;
        } else {
            SocialPostLike like = new SocialPostLike();
            like.setPost(post);
            like.setUser(viewer);
            likeRepository.save(like);
            liked = true;
            if (!post.getAuthor().getUserId().equals(viewer.getUserId())) {
                notifySafely(post.getAuthor(), post.getEvent(), "LIKE", viewer.getName() + " liked your post.");
            }
        }
        return Map.of("liked", liked, "likeCount", likeRepository.countByPost_Id(postId));
    }

    @Transactional
    public Map<String, Object> toggleSave(Long postId, String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        SocialPost post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found"));
        Optional<SocialSavedPost> existing = savedPostRepository.findByPost_IdAndUser_UserId(postId, viewer.getUserId());
        boolean saved;
        if (existing.isPresent()) {
            savedPostRepository.delete(existing.get());
            saved = false;
        } else {
            SocialSavedPost sp = new SocialSavedPost();
            sp.setPost(post);
            sp.setUser(viewer);
            savedPostRepository.save(sp);
            saved = true;
        }
        return Map.of("saved", saved);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getComments(Long postId, String viewerEmail) {
        requireUser(viewerEmail);
        return commentRepository.findByPost_IdOrderByCreatedAtAsc(postId).stream()
                .map(this::toCommentMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> addComment(Long postId, String viewerEmail, String content) {
        User viewer = requireUser(viewerEmail);
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Comment cannot be empty");
        }
        String trimmed = content.trim();
        if (trimmed.length() > 1000) {
            throw new IllegalArgumentException("Comment must be 1000 characters or less");
        }
        SocialPost post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found"));
        SocialPostComment comment = new SocialPostComment();
        comment.setPost(post);
        comment.setAuthor(viewer);
        comment.setContent(trimmed);
        SocialPostComment saved = commentRepository.save(comment);
        if (!post.getAuthor().getUserId().equals(viewer.getUserId())) {
            notifySafely(post.getAuthor(), post.getEvent(), "COMMENT", viewer.getName() + " commented: " + trimmed.substring(0, Math.min(60, trimmed.length())));
        }
        return toCommentMap(saved);
    }

    // ---- Direct & Group Messaging ----

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMyConversations(String viewerEmail) {
        User viewer = requireUser(viewerEmail);
        return conversationRepository.findAllForUserOrderByLastMessageAtDesc(viewer.getUserId()).stream()
                .map(c -> toConversationMap(c, viewer.getUserId()))
                .toList();
    }

    @Transactional
    public Map<String, Object> getOrCreateDirectConversation(String viewerEmail, Long targetUserId) {
        User viewer = requireUser(viewerEmail);
        if (viewer.getUserId().equals(targetUserId)) {
            throw new IllegalArgumentException("Cannot message yourself");
        }
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("Recipient not found"));
        assertCanCommunicate(viewer, target);

        SocialConversation conv = conversationRepository
                .findDirectBetween(viewer.getUserId(), target.getUserId())
                .orElseGet(() -> {
                    SocialConversation c = new SocialConversation();
                    c.setGroupConversation(false);
                    c.setCreatedBy(viewer);
                    SocialConversation saved = conversationRepository.save(c);
                    addMember(saved, viewer);
                    addMember(saved, target);
                    return saved;
                });
        return toConversationMap(conv, viewer.getUserId());
    }

    @Transactional
    public Map<String, Object> createGroupConversation(String viewerEmail, String title, List<Long> memberIds, Long eventId) {
        User viewer = requireUser(viewerEmail);
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Group title is required");
        }
        SocialConversation conv = new SocialConversation();
        conv.setGroupConversation(true);
        conv.setTitle(title.trim());
        conv.setCreatedBy(viewer);
        if (eventId != null) {
            eventRepository.findById(eventId).ifPresent(conv::setEvent);
        }
        SocialConversation saved = conversationRepository.save(conv);
        addMember(saved, viewer);
        if (memberIds != null) {
            for (Long memberId : new LinkedHashSet<>(memberIds)) {
                if (memberId != null && !memberId.equals(viewer.getUserId())) {
                    boolean iFollowThem = followRepository.findByFollower_UserIdAndFollowing_UserId(viewer.getUserId(), memberId)
                            .map(f -> "ACCEPTED".equalsIgnoreCase(f.getStatus()))
                            .orElse(false);
                    boolean theyFollowMe = followRepository.findByFollower_UserIdAndFollowing_UserId(memberId, viewer.getUserId())
                            .map(f -> "ACCEPTED".equalsIgnoreCase(f.getStatus()))
                            .orElse(false);
                    if (!iFollowThem || !theyFollowMe) {
                        throw new IllegalArgumentException("You can only add users who mutually follow each other to a group.");
                    }
                    userRepository.findById(memberId).ifPresent(u -> {
                        if (isPermittedCommunityUser(u)) {
                            addMember(saved, u);
                        }
                    });
                }
            }
        }
        return toConversationMap(saved, viewer.getUserId());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMessages(Long conversationId, String viewerEmail, int page, int size) {
        User viewer = requireUser(viewerEmail);
        if (!memberRepository.existsByConversation_IdAndUser_UserId(conversationId, viewer.getUserId())) {
            throw new AccessDeniedException("You are not a member of this conversation");
        }
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(size, 1), 50));
        List<SocialMessage> desc = messageRepository.findByConversation_IdOrderByCreatedAtDesc(conversationId, pageable).getContent();
        List<Map<String, Object>> asc = new ArrayList<>();
        for (int i = desc.size() - 1; i >= 0; i--) {
            asc.add(toMessageMap(desc.get(i)));
        }
        return asc;
    }

    @Transactional
    public Map<String, Object> sendMessage(Long conversationId, String viewerEmail, String content, String mediaUrl) {
        User viewer = requireUser(viewerEmail);
        SocialConversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found"));
        if (!memberRepository.existsByConversation_IdAndUser_UserId(conversationId, viewer.getUserId())) {
            throw new AccessDeniedException("You are not a member of this conversation");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Message cannot be empty");
        }
        SocialMessage msg = new SocialMessage();
        msg.setConversation(conv);
        msg.setSender(viewer);
        msg.setContent(content.trim());
        if (mediaUrl != null && !mediaUrl.isBlank()) {
            msg.setMediaUrl(mediaUrl.trim());
        }
        SocialMessage saved = messageRepository.save(msg);
        conv.setLastMessageAt(LocalDateTime.now());
        conversationRepository.save(conv);

        String type = conv.isGroupConversation() ? "GROUP_CHAT" : "DIRECT_MESSAGE";
        String label = conv.isGroupConversation() ? "in " + conv.getTitle() : "";
        for (SocialConversationMember member : memberRepository.findByConversation_Id(conversationId)) {
            if (!member.getUser().getUserId().equals(viewer.getUserId())) {
                notifySafely(member.getUser(), conv.getEvent(), type,
                        "New message from " + viewer.getName() + (label.isEmpty() ? "" : " " + label));
            }
        }
        return toMessageMap(saved);
    }

    // ---- Helpers ----

    private void addMember(SocialConversation conv, User user) {
        if (!memberRepository.existsByConversation_IdAndUser_UserId(conv.getId(), user.getUserId())) {
            SocialConversationMember m = new SocialConversationMember();
            m.setConversation(conv);
            m.setUser(user);
            memberRepository.save(m);
        }
    }

    private void notifySafely(User recipient, Event event, String type, String message) {
        try {
            notificationService.createUserNotification(recipient, event, type, message);
        } catch (Exception ignored) {
            // Notifications must not break core social operations.
        }
    }

    private Map<String, Object> toProfileSummary(User user, Long viewerId) {
        String followStatus = "NONE";
        if (!user.getUserId().equals(viewerId)) {
            followStatus = followRepository.findByFollower_UserIdAndFollowing_UserId(viewerId, user.getUserId())
                    .map(UserFollow::getStatus)
                    .orElse("NONE");
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", user.getUserId());
        m.put("name", user.getName());
        m.put("username", user.getUsername());
        m.put("role", user.getRole());
        m.put("adminScope", user.getAdminScope());
        m.put("collegeName", user.getCollege() != null ? user.getCollege().getCollegeName() : null);
        m.put("department", user.getDepartment());
        m.put("year", user.getYear());
        m.put("bio", user.getBio());
        m.put("profilePhoto", user.getProfilePhoto());
        m.put("postsCount", postRepository.findByAuthor_UserIdOrderByCreatedAtDesc(user.getUserId(), PageRequest.of(0, 1)).getTotalElements());
        m.put("followersCount", followRepository.countByFollowing_UserIdAndStatus(user.getUserId(), "ACCEPTED"));
        m.put("followingCount", followRepository.countByFollower_UserIdAndStatus(user.getUserId(), "ACCEPTED"));
        m.put("followStatus", followStatus);
        m.put("following", "ACCEPTED".equalsIgnoreCase(followStatus));
        return m;
    }

    private Map<String, Object> toPostMap(SocialPost post, Long viewerId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("postId", post.getId());
        m.put("content", post.getContent());
        m.put("mediaUrl", post.getMediaUrl());
        m.put("mediaType", post.getMediaType());
        m.put("createdAt", post.getCreatedAt());
        m.put("authorId", post.getAuthor().getUserId());
        m.put("authorName", post.getAuthor().getName());
        m.put("authorUsername", post.getAuthor().getUsername());
        m.put("authorPhoto", post.getAuthor().getProfilePhoto());
        m.put("authorDepartment", post.getAuthor().getDepartment());
        m.put("authorCollege", post.getAuthor().getCollege() != null ? post.getAuthor().getCollege().getCollegeName() : null);
        m.put("eventId", post.getEvent() != null ? post.getEvent().getEventId() : null);
        m.put("eventName", post.getEvent() != null ? post.getEvent().getEventName() : null);
        m.put("likeCount", likeRepository.countByPost_Id(post.getId()));
        m.put("commentCount", commentRepository.countByPost_Id(post.getId()));
        m.put("likedByMe", likeRepository.existsByPost_IdAndUser_UserId(post.getId(), viewerId));
        m.put("savedByMe", savedPostRepository.existsByPost_IdAndUser_UserId(post.getId(), viewerId));
        return m;
    }

    private Map<String, Object> toCommentMap(SocialPostComment comment) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("commentId", comment.getId());
        m.put("authorId", comment.getAuthor().getUserId());
        m.put("authorName", comment.getAuthor().getName());
        m.put("authorUsername", comment.getAuthor().getUsername());
        m.put("authorPhoto", comment.getAuthor().getProfilePhoto());
        m.put("content", comment.getContent());
        m.put("createdAt", comment.getCreatedAt());
        return m;
    }

    private Map<String, Object> toConversationMap(SocialConversation conv, Long viewerId) {
        List<SocialConversationMember> members = memberRepository.findByConversation_Id(conv.getId());
        List<Map<String, Object>> memberList = members.stream().map(mem -> {
            Map<String, Object> u = new LinkedHashMap<>();
            u.put("userId", mem.getUser().getUserId());
            u.put("name", mem.getUser().getName());
            u.put("username", mem.getUser().getUsername());
            u.put("profilePhoto", mem.getUser().getProfilePhoto());
            return u;
        }).toList();

        String displayTitle = conv.getTitle();
        if (!conv.isGroupConversation()) {
            displayTitle = members.stream()
                    .map(SocialConversationMember::getUser)
                    .filter(u -> !u.getUserId().equals(viewerId))
                    .map(u -> u.getUsername() != null ? u.getName() + " (@" + u.getUsername() + ")" : u.getName())
                    .findFirst()
                    .orElse("Direct Message");
        }

        Optional<SocialMessage> lastMsg = messageRepository.findTopByConversation_IdOrderByCreatedAtDesc(conv.getId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("conversationId", conv.getId());
        m.put("isGroup", conv.isGroupConversation());
        m.put("title", displayTitle);
        m.put("eventId", conv.getEvent() != null ? conv.getEvent().getEventId() : null);
        m.put("eventName", conv.getEvent() != null ? conv.getEvent().getEventName() : null);
        m.put("members", memberList);
        m.put("lastMessage", lastMsg.map(SocialMessage::getContent).orElse(""));
        m.put("lastMessageAt", conv.getLastMessageAt());
        return m;
    }

    private Map<String, Object> toMessageMap(SocialMessage msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("messageId", msg.getId());
        m.put("senderId", msg.getSender().getUserId());
        m.put("senderName", msg.getSender().getName());
        m.put("senderUsername", msg.getSender().getUsername());
        m.put("senderPhoto", msg.getSender().getProfilePhoto());
        m.put("content", msg.getContent());
        m.put("mediaUrl", msg.getMediaUrl());
        m.put("createdAt", msg.getCreatedAt());
        return m;
    }
}
