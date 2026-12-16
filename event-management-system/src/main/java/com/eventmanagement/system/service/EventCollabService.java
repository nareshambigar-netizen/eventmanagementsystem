package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.*;
import com.eventmanagement.system.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class EventCollabService {

    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final RegistrationRepository registrationRepository;
    private final EventCollabPostRepository postRepository;
    private final EventPollRepository pollRepository;
    private final EventPollVoteRepository voteRepository;
    private final EventDocumentRepository documentRepository;
    private final SocialConversationRepository conversationRepository;
    private final SocialConversationMemberRepository memberRepository;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;

    public EventCollabService(
            EventRepository eventRepository,
            UserRepository userRepository,
            RegistrationRepository registrationRepository,
            EventCollabPostRepository postRepository,
            EventPollRepository pollRepository,
            EventPollVoteRepository voteRepository,
            EventDocumentRepository documentRepository,
            SocialConversationRepository conversationRepository,
            SocialConversationMemberRepository memberRepository,
            NotificationService notificationService,
            EmailService emailService,
            ObjectMapper objectMapper) {
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.registrationRepository = registrationRepository;
        this.postRepository = postRepository;
        this.pollRepository = pollRepository;
        this.voteRepository = voteRepository;
        this.documentRepository = documentRepository;
        this.conversationRepository = conversationRepository;
        this.memberRepository = memberRepository;
        this.notificationService = notificationService;
        this.emailService = emailService;
        this.objectMapper = objectMapper;
    }

    private User requirePermittedUser(String email) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if ("ADMIN".equalsIgnoreCase(user.getRole())
                && (user.getAdminScope() == null || "NONE".equalsIgnoreCase(user.getAdminScope()))) {
            throw new AccessDeniedException("Admin approval is required before accessing Event Collaboration.");
        }
        return user;
    }

    private boolean isApprovedAdmin(User user) {
        return "ADMIN".equalsIgnoreCase(user.getRole())
                && user.getAdminScope() != null
                && !"NONE".equalsIgnoreCase(user.getAdminScope());
    }

    private Registration findActiveRegistration(Long userId, Long eventId) {
        return registrationRepository.findByUser_UserIdAndEvent_EventId(userId, eventId)
                .filter(r -> !"CANCELLED".equalsIgnoreCase(r.getRegistrationStatus()))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getWorkspace(Long eventId, String viewerEmail) {
        User viewer = requirePermittedUser(viewerEmail);
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found"));
        boolean admin = isApprovedAdmin(viewer);
        Registration myReg = findActiveRegistration(viewer.getUserId(), eventId);
        String myTeamName = (myReg != null && Boolean.TRUE.equals(myReg.getIsGroupRegistration()))
                ? myReg.getTeamName()
                : null;

        List<EventCollabPost> allPosts = postRepository.findByEvent_EventIdOrderByPinnedDescCreatedAtDesc(eventId);
        List<Map<String, Object>> publicPosts = allPosts.stream()
                .filter(p -> !"TEAM".equalsIgnoreCase(p.getPostKind()))
                .map(p -> toPostMap(p, viewer.getUserId()))
                .toList();

        List<Map<String, Object>> teamPosts = allPosts.stream()
                .filter(p -> "TEAM".equalsIgnoreCase(p.getPostKind()))
                .filter(p -> admin || (myTeamName != null && p.getTeamName() != null && myTeamName.equalsIgnoreCase(p.getTeamName())))
                .map(p -> toPostMap(p, viewer.getUserId()))
                .toList();

        List<Map<String, Object>> polls = pollRepository.findByEvent_EventIdOrderByCreatedAtDesc(eventId).stream()
                .map(poll -> toPollMap(poll, viewer.getUserId()))
                .toList();

        List<Map<String, Object>> documents = documentRepository.findByEvent_EventIdOrderByCreatedAtDesc(eventId).stream()
                .map(this::toDocMap)
                .toList();

        Map<String, Object> groupInfo = conversationRepository
                .findFirstByEvent_EventIdAndGroupConversationTrue(eventId)
                .map(c -> {
                    Map<String, Object> g = new LinkedHashMap<>();
                    g.put("conversationId", c.getId());
                    g.put("title", c.getTitle());
                    g.put("joined", memberRepository.existsByConversation_IdAndUser_UserId(c.getId(), viewer.getUserId()));
                    g.put("memberCount", memberRepository.findByConversation_Id(c.getId()).size());
                    return g;
                })
                .orElse(null);

        Map<String, Object> workspace = new LinkedHashMap<>();
        workspace.put("eventId", event.getEventId());
        workspace.put("eventName", event.getEventName());
        workspace.put("myTeamName", myTeamName);
        workspace.put("myTeamMembers", myReg != null ? myReg.getTeamMembers() : null);
        workspace.put("isAdmin", admin);
        workspace.put("posts", publicPosts);
        workspace.put("teamPosts", teamPosts);
        workspace.put("polls", polls);
        workspace.put("documents", documents);
        workspace.put("communityGroup", groupInfo);
        return workspace;
    }

    @Transactional
    public Map<String, Object> createPost(Long eventId, String viewerEmail, PostRequest req) {
        User author = requirePermittedUser(viewerEmail);
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found"));
        if (req == null || req.content() == null || req.content().isBlank()) {
            throw new IllegalArgumentException("Message content is required");
        }
        String kind = req.postKind() == null ? "FORUM" : req.postKind().trim().toUpperCase();
        if (!Set.of("FORUM", "QA", "ASK_ORGANIZER", "ANNOUNCEMENT", "ROOM", "TEAM").contains(kind)) {
            throw new IllegalArgumentException("Unsupported post type");
        }

        boolean admin = isApprovedAdmin(author);
        if ("ANNOUNCEMENT".equals(kind) && !admin) {
            throw new AccessDeniedException("Only approved administrators can post official announcements.");
        }

        String resolvedTeamName = null;
        if ("TEAM".equals(kind)) {
            Registration reg = findActiveRegistration(author.getUserId(), eventId);
            if (!admin && (reg == null || !Boolean.TRUE.equals(reg.getIsGroupRegistration()) || reg.getTeamName() == null)) {
                throw new AccessDeniedException("Private team space is available to registered team members of this event.");
            }
            resolvedTeamName = admin && req.teamName() != null && !req.teamName().isBlank()
                    ? req.teamName().trim()
                    : (reg != null ? reg.getTeamName() : "Admin Team");
        }

        EventCollabPost post = new EventCollabPost();
        post.setEvent(event);
        post.setAuthor(author);
        post.setPostKind(kind);
        post.setTitle(req.title() != null && !req.title().isBlank() ? req.title().trim() : null);
        post.setContent(req.content().trim());
        post.setAnonymous(Boolean.TRUE.equals(req.anonymous()) && ("QA".equals(kind) || "FORUM".equals(kind)));
        post.setTeamName(resolvedTeamName);
        post.setParentId(req.parentId());
        post.setPinned("ANNOUNCEMENT".equals(kind) || Boolean.TRUE.equals(req.pinned()) && admin);

        EventCollabPost saved = postRepository.save(post);

        if ("ASK_ORGANIZER".equals(kind) && event.getCreatedBy() != null && !event.getCreatedBy().getUserId().equals(author.getUserId())) {
            notifySafely(event.getCreatedBy(), event, "EVENT_QA",
                    "New organizer question on '" + event.getEventName() + "': " + shorten(post.getContent(), 80));
        }
        return toPostMap(saved, author.getUserId());
    }

    @Transactional
    public Map<String, Object> upvotePost(Long eventId, Long postId, String viewerEmail) {
        User viewer = requirePermittedUser(viewerEmail);
        EventCollabPost post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Post not found"));
        if (!post.getEvent().getEventId().equals(eventId)) {
            throw new IllegalArgumentException("Post does not belong to this event");
        }
        post.setUpvotes(post.getUpvotes() + 1);
        return toPostMap(postRepository.save(post), viewer.getUserId());
    }

    @Transactional
    public Map<String, Object> answerPost(Long eventId, Long postId, String viewerEmail, String answerText) {
        User admin = requirePermittedUser(viewerEmail);
        if (!isApprovedAdmin(admin)) {
            throw new AccessDeniedException("Only approved administrators can mark questions answered.");
        }
        EventCollabPost question = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("Question not found"));
        if (!question.getEvent().getEventId().equals(eventId)) {
            throw new IllegalArgumentException("Question does not belong to this event");
        }
        question.setAnswered(true);
        postRepository.save(question);

        if (answerText != null && !answerText.isBlank()) {
            EventCollabPost reply = new EventCollabPost();
            reply.setEvent(question.getEvent());
            reply.setAuthor(admin);
            reply.setPostKind(question.getPostKind());
            reply.setParentId(question.getId());
            reply.setContent(answerText.trim());
            reply.setAnswered(true);
            postRepository.save(reply);
            if (!question.getAuthor().getUserId().equals(admin.getUserId())) {
                notifySafely(question.getAuthor(), question.getEvent(), "EVENT_QA",
                        "An organizer answered your question on '" + question.getEvent().getEventName() + "'.");
            }
        }
        return toPostMap(question, admin.getUserId());
    }

    @Transactional
    public Map<String, Object> broadcastToParticipants(Long eventId, String adminEmail, String title, String message) {
        User admin = requirePermittedUser(adminEmail);
        if (!isApprovedAdmin(admin)) {
            throw new AccessDeniedException("Only approved administrators can broadcast to participants.");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Broadcast message is required");
        }
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found"));

        EventCollabPost announcement = new EventCollabPost();
        announcement.setEvent(event);
        announcement.setAuthor(admin);
        announcement.setPostKind("ANNOUNCEMENT");
        announcement.setTitle(title != null && !title.isBlank() ? title.trim() : "Organizer Broadcast");
        announcement.setContent(message.trim());
        announcement.setPinned(true);
        postRepository.save(announcement);

        List<Registration> regs = registrationRepository.findByEvent_EventId(eventId);
        Set<Long> notified = new HashSet<>();
        for (Registration reg : regs) {
            if ("CANCELLED".equalsIgnoreCase(reg.getRegistrationStatus())) continue;
            User participant = reg.getUser();
            if (participant != null && notified.add(participant.getUserId())) {
                notifySafely(participant, event, "EVENT_BROADCAST",
                        "[" + event.getEventName() + "] " + announcement.getTitle() + ": " + message.trim());
                if (emailService.isMailTransportConfigured()) {
                    try {
                        emailService.sendEmail(participant.getEmail(),
                                "Announcement: " + event.getEventName(),
                                "Hello " + participant.getName() + ",\n\n" + message.trim() + "\n\n— EventSphere");
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return Map.of("notifiedParticipants", notified.size(), "announcement", toPostMap(announcement, admin.getUserId()));
    }

    @Transactional
    public Map<String, Object> sendTeamReminders(Long eventId, String adminEmail) {
        User admin = requirePermittedUser(adminEmail);
        if (!isApprovedAdmin(admin)) {
            throw new AccessDeniedException("Only approved administrators can send reminders.");
        }
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found"));
        int count = dispatchRemindersForEvent(event, true);
        return Map.of("remindedCount", count);
    }

    @Transactional
    public int dispatchRemindersForEvent(Event event, boolean force) {
        List<Registration> regs = registrationRepository.findByEvent_EventIdAndRegistrationStatus(event.getEventId(), "REGISTERED");
        int count = 0;
        for (Registration reg : regs) {
            if (!force && Boolean.TRUE.equals(reg.getReminderSent())) continue;
            User participant = reg.getUser();
            if (participant == null) continue;
            String teamNote = Boolean.TRUE.equals(reg.getIsGroupRegistration()) && reg.getTeamName() != null
                    ? " (Team: " + reg.getTeamName() + ")"
                    : "";
            String msg = "Reminder: '" + event.getEventName() + "'" + teamNote
                    + " takes place on " + (event.getEventDate() != null ? event.getEventDate() : "soon")
                    + " at " + (event.getVenue() != null ? event.getVenue() : "campus") + ".";
            notifySafely(participant, event, "TEAM_REMINDER", msg);
            reg.setReminderSent(true);
            registrationRepository.save(reg);
            count++;
        }
        return count;
    }

    @Transactional
    public Map<String, Object> createPoll(Long eventId, String adminEmail, PollRequest req) {
        User admin = requirePermittedUser(adminEmail);
        if (!isApprovedAdmin(admin)) {
            throw new AccessDeniedException("Only approved administrators can create polls.");
        }
        if (req == null || req.question() == null || req.question().isBlank()
                || req.options() == null || req.options().size() < 2) {
            throw new IllegalArgumentException("Poll question and at least 2 options are required");
        }
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found"));
        List<String> cleanOptions = req.options().stream()
                .filter(o -> o != null && !o.isBlank())
                .map(String::trim)
                .limit(6)
                .toList();
        if (cleanOptions.size() < 2) {
            throw new IllegalArgumentException("Provide at least 2 non-empty poll options");
        }
        try {
            EventPoll poll = new EventPoll();
            poll.setEvent(event);
            poll.setCreatedBy(admin);
            poll.setQuestion(req.question().trim());
            poll.setOptionsJson(objectMapper.writeValueAsString(cleanOptions));
            poll.setActive(true);
            return toPollMap(pollRepository.save(poll), admin.getUserId());
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create poll", ex);
        }
    }

    @Transactional
    public Map<String, Object> votePoll(Long eventId, Long pollId, String viewerEmail, int optionIndex) {
        User viewer = requirePermittedUser(viewerEmail);
        EventPoll poll = pollRepository.findById(pollId)
                .orElseThrow(() -> new IllegalArgumentException("Poll not found"));
        if (!poll.getEvent().getEventId().equals(eventId)) {
            throw new IllegalArgumentException("Poll does not belong to this event");
        }
        List<String> options = parseOptions(poll.getOptionsJson());
        if (optionIndex < 0 || optionIndex >= options.size()) {
            throw new IllegalArgumentException("Invalid poll option selected");
        }
        EventPollVote vote = voteRepository.findByPoll_IdAndUser_UserId(pollId, viewer.getUserId())
                .orElseGet(EventPollVote::new);
        vote.setPoll(poll);
        vote.setUser(viewer);
        vote.setOptionIndex(optionIndex);
        voteRepository.save(vote);
        return toPollMap(poll, viewer.getUserId());
    }

    @Transactional
    public Map<String, Object> addDocument(Long eventId, String viewerEmail, DocumentRequest req) {
        User uploader = requirePermittedUser(viewerEmail);
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found"));
        if (!isApprovedAdmin(uploader) && findActiveRegistration(uploader.getUserId(), eventId) == null) {
            throw new AccessDeniedException("Only event administrators or registered participants can share documents.");
        }
        if (req == null || req.title() == null || req.title().isBlank()
                || req.fileUrl() == null || req.fileUrl().isBlank()) {
            throw new IllegalArgumentException("Document title and URL are required");
        }
        String url = req.fileUrl().trim();
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            throw new IllegalArgumentException("Document URL must start with http:// or https://");
        }
        EventDocument doc = new EventDocument();
        doc.setEvent(event);
        doc.setUploadedBy(uploader);
        doc.setTitle(req.title().trim());
        doc.setDescription(req.description() != null ? req.description().trim() : null);
        doc.setFileUrl(url);
        doc.setFileType(req.fileType() != null && !req.fileType().isBlank() ? req.fileType().trim().toUpperCase() : "LINK");
        return toDocMap(documentRepository.save(doc));
    }

    @Transactional
    public void deleteDocument(Long eventId, Long docId, String viewerEmail) {
        User viewer = requirePermittedUser(viewerEmail);
        EventDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        if (!doc.getEvent().getEventId().equals(eventId)) {
            throw new IllegalArgumentException("Document does not belong to this event");
        }
        if (!isApprovedAdmin(viewer) && !doc.getUploadedBy().getUserId().equals(viewer.getUserId())) {
            throw new AccessDeniedException("You cannot remove this document");
        }
        documentRepository.delete(doc);
    }

    @Transactional
    public Map<String, Object> joinOrCreateCommunityGroup(Long eventId, String viewerEmail) {
        User viewer = requirePermittedUser(viewerEmail);
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found"));

        SocialConversation group = conversationRepository
                .findFirstByEvent_EventIdAndGroupConversationTrue(eventId)
                .orElseGet(() -> {
                    SocialConversation c = new SocialConversation();
                    c.setGroupConversation(true);
                    c.setTitle(event.getEventName() + " Community");
                    c.setEvent(event);
                    c.setCreatedBy(viewer);
                    c.setLastMessageAt(LocalDateTime.now());
                    return conversationRepository.save(c);
                });

        if (!memberRepository.existsByConversation_IdAndUser_UserId(group.getId(), viewer.getUserId())) {
            SocialConversationMember mem = new SocialConversationMember();
            mem.setConversation(group);
            mem.setUser(viewer);
            memberRepository.save(mem);
        }

        return Map.of(
                "conversationId", group.getId(),
                "title", group.getTitle(),
                "joined", true,
                "memberCount", memberRepository.findByConversation_Id(group.getId()).size()
        );
    }

    private void notifySafely(User recipient, Event event, String type, String message) {
        try {
            notificationService.createUserNotification(recipient, event, type, message);
        } catch (Exception ignored) {
        }
    }

    private List<String> parseOptions(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private Map<String, Object> toPostMap(EventCollabPost p, Long viewerId) {
        boolean anon = Boolean.TRUE.equals(p.getAnonymous());
        boolean isOwn = p.getAuthor().getUserId().equals(viewerId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("postKind", p.getPostKind());
        m.put("title", p.getTitle());
        m.put("content", p.getContent());
        m.put("anonymous", anon);
        m.put("teamName", p.getTeamName());
        m.put("parentId", p.getParentId());
        m.put("upvotes", p.getUpvotes());
        m.put("answered", Boolean.TRUE.equals(p.getAnswered()));
        m.put("pinned", Boolean.TRUE.equals(p.getPinned()));
        m.put("createdAt", p.getCreatedAt());
        m.put("authorId", anon ? null : p.getAuthor().getUserId());
        m.put("authorName", anon ? (isOwn ? "Anonymous (You)" : "Anonymous Participant") : p.getAuthor().getName());
        m.put("authorRole", anon ? null : p.getAuthor().getRole());
        return m;
    }

    private Map<String, Object> toPollMap(EventPoll poll, Long viewerId) {
        List<String> options = parseOptions(poll.getOptionsJson());
        List<EventPollVote> votes = voteRepository.findByPoll_Id(poll.getId());
        int[] counts = new int[options.size()];
        Integer myVoteIndex = null;
        for (EventPollVote v : votes) {
            if (v.getOptionIndex() >= 0 && v.getOptionIndex() < counts.length) {
                counts[v.getOptionIndex()]++;
            }
            if (v.getUser().getUserId().equals(viewerId)) {
                myVoteIndex = v.getOptionIndex();
            }
        }
        List<Map<String, Object>> optionRows = new ArrayList<>();
        int total = votes.size();
        for (int i = 0; i < options.size(); i++) {
            int c = counts[i];
            int pct = total > 0 ? Math.round((c * 100f) / total) : 0;
            optionRows.add(Map.of("index", i, "label", options.get(i), "votes", c, "percent", pct));
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", poll.getId());
        m.put("question", poll.getQuestion());
        m.put("active", Boolean.TRUE.equals(poll.getActive()));
        m.put("totalVotes", total);
        m.put("myVoteIndex", myVoteIndex);
        m.put("options", optionRows);
        return m;
    }

    private Map<String, Object> toDocMap(EventDocument d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("title", d.getTitle());
        m.put("description", d.getDescription());
        m.put("fileUrl", d.getFileUrl());
        m.put("fileType", d.getFileType());
        m.put("uploadedByName", d.getUploadedBy().getName());
        m.put("createdAt", d.getCreatedAt());
        return m;
    }

    private static String shorten(String text, int max) {
        if (text == null || text.length() <= max) return text;
        return text.substring(0, max) + "…";
    }

    public record PostRequest(String postKind, String title, String content, Boolean anonymous, String teamName, Long parentId, Boolean pinned) {}
    public record PollRequest(String question, List<String> options) {}
    public record DocumentRequest(String title, String description, String fileUrl, String fileType) {}
}
