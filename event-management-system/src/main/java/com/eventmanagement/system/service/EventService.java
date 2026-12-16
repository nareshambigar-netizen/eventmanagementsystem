package com.eventmanagement.system.service;

import com.eventmanagement.system.dto.EventRequest;
import com.eventmanagement.system.dto.EventResponse;
import com.eventmanagement.system.entity.Event;
import com.eventmanagement.system.entity.Notification;
import com.eventmanagement.system.entity.Payment;
import com.eventmanagement.system.entity.EventCategory;
import com.eventmanagement.system.entity.Organizer;
import com.eventmanagement.system.entity.Registration;
import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.entity.College;
import com.eventmanagement.system.repository.CollegeRepository;
import com.eventmanagement.system.repository.EventRepository;
import com.eventmanagement.system.repository.EventCategoryRepository;
import com.eventmanagement.system.repository.OrganizerRepository;
import com.eventmanagement.system.repository.UserRepository;
import com.eventmanagement.system.repository.RegistrationRepository;
import com.eventmanagement.system.repository.PaymentRepository;
import com.eventmanagement.system.repository.NotificationRepository;
import com.eventmanagement.system.repository.FeedbackRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class EventService {

    private static final int PENDING_PAYMENT_MINUTES = 15;

    private static final Logger logger =
            LoggerFactory.getLogger(EventService.class);

    private final EventRepository eventRepository;
    private final EventCategoryRepository eventCategoryRepository;
    private final OrganizerRepository organizerRepository;
    private final UserRepository userRepository;
    private final RegistrationRepository registrationRepository;
    private final PaymentRepository paymentRepository;
    private final NotificationRepository notificationRepository;
    private final EmailService emailService;
    private final CollegeRepository collegeRepository;
    private final FeedbackRepository feedbackRepository;
    private final NotificationPushPublisher notificationPushPublisher;

    public EventService(
            EventRepository eventRepository,
            EventCategoryRepository eventCategoryRepository,
            OrganizerRepository organizerRepository,
            UserRepository userRepository,
            RegistrationRepository registrationRepository,
            PaymentRepository paymentRepository,
            NotificationRepository notificationRepository,
            EmailService emailService,
            CollegeRepository collegeRepository,
            FeedbackRepository feedbackRepository,
            NotificationPushPublisher notificationPushPublisher) {

        this.eventRepository = eventRepository;
        this.eventCategoryRepository = eventCategoryRepository;
        this.organizerRepository = organizerRepository;
        this.userRepository = userRepository;
        this.registrationRepository = registrationRepository;
        this.paymentRepository = paymentRepository;
        this.notificationRepository = notificationRepository;
        this.emailService = emailService;
        this.collegeRepository = collegeRepository;
        this.feedbackRepository = feedbackRepository;
        this.notificationPushPublisher = notificationPushPublisher;
    }

    // Create a new event
    @Transactional
    @CacheEvict(cacheNames = {"publishedEvents", "eventById"}, allEntries = true)
    public EventResponse createEvent(
            EventRequest request,
            String adminEmail) {

        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new IllegalArgumentException("Administrator account not found"));
        if (request != null && request.getOrganizerId() == null) {
            String orgLabel = admin.getCollege() != null
                    ? admin.getCollege().getCollegeName() + (admin.getDepartment() != null && !admin.getDepartment().isBlank() ? " — " + admin.getDepartment() : "")
                    : "EventSphere Admin";
            request.setOrganizerId(resolveOrCreateOrganizerForUser(admin, orgLabel).getOrganizerId());
        }
        return createEventWithApproval(request, adminEmail, "APPROVED");
    }

    private boolean isApprovedAdminUser(User user) {
        return user != null
                && "ADMIN".equalsIgnoreCase(user.getRole())
                && user.getAdminScope() != null
                && !"NONE".equalsIgnoreCase(user.getAdminScope());
    }

    private boolean isSameCollegeAndDepartment(User admin, Event event) {
        if (!isApprovedAdminUser(admin) || event == null) return false;
        if (event.getApprovalCollege() == null) return true;
        if (admin.getCollege() == null
                || admin.getDepartment() == null
                || admin.getDepartment().isBlank()
                || event.getApprovalDepartment() == null
                || event.getApprovalDepartment().isBlank()) {
            return false;
        }
        return Objects.equals(admin.getCollege().getCollegeId(), event.getApprovalCollege().getCollegeId())
                && admin.getDepartment().trim().equalsIgnoreCase(event.getApprovalDepartment().trim());
    }

    private Organizer resolveOrCreateOrganizerForUser(User user, String orgName) {
        return organizerRepository.findByUser_UserId(user.getUserId())
                .or(() -> organizerRepository.findByEmailIgnoreCase(user.getEmail()))
                .map(existing -> {
                    if (existing.getUser() == null) {
                        existing.setUser(user);
                        return organizerRepository.save(existing);
                    }
                    return existing;
                })
                .orElseGet(() -> {
                    Organizer profile = new Organizer();
                    profile.setOrganizerName(user.getName());
                    profile.setContactPerson(user.getName());
                    profile.setEmail(user.getEmail());
                    profile.setMobile(user.getMobile());
                    profile.setOrganizationName(orgName);
                    profile.setUser(user);
                    return organizerRepository.save(profile);
                });
    }

    @Transactional
    public EventResponse createOrganizerEvent(EventRequest request, String organizerEmail) {
        User organizerUser = userRepository.findByEmail(organizerEmail)
                .orElseThrow(() -> new IllegalArgumentException("Organizer account not found"));
        Organizer organizer = organizerRepository.findByUser_UserId(organizerUser.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("Organizer profile not found"));
        request.setOrganizerId(organizer.getOrganizerId());
        return createEventWithApproval(request, organizerEmail, "PENDING");
    }

    @Transactional
    @CacheEvict(cacheNames = {"publishedEvents", "eventById"}, allEntries = true)
    public EventResponse createParticipantProposal(EventRequest request, Long collegeId, String department, String email) {
        if (request == null) throw new IllegalArgumentException("Enter the event details");
        User submitter = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Student account not found"));
        if (!"STUDENT".equalsIgnoreCase(submitter.getRole())) throw new IllegalArgumentException("Only student accounts can submit event proposals");
        College college = submitter.getCollege() != null
                ? submitter.getCollege()
                : (collegeId != null ? collegeRepository.findById(collegeId).orElseThrow(() -> new IllegalArgumentException("Select a valid college")) : null);
        String resolvedDepartment = submitter.getDepartment() != null && !submitter.getDepartment().isBlank()
                ? submitter.getDepartment().trim()
                : (department != null ? department.trim() : "");
        if (college == null || resolvedDepartment.isBlank()) throw new IllegalArgumentException("Choose the college and department that should review this event");
        Organizer organizer = resolveOrCreateOrganizerForUser(submitter, college.getCollegeName() + " — " + resolvedDepartment);
        request.setOrganizerId(organizer.getOrganizerId());
        EventResponse response = createEventWithApproval(request, email, "PENDING");
        Event event = eventRepository.findById(response.getEventId()).orElseThrow();
        event.setApprovalCollege(college);
        event.setApprovalDepartment(resolvedDepartment);
        Event savedProposal = eventRepository.save(event);

        // Route notification strictly to approved admins matching this student's college and department.
        for (User candidateAdmin : userRepository.findByRoleOrderByCreatedAtAsc("ADMIN")) {
            if (isSameCollegeAndDepartment(candidateAdmin, savedProposal)) {
                try {
                    createEventNotification(
                            candidateAdmin,
                            savedProposal,
                            "EVENT_PROPOSAL",
                            "New student event proposal '" + savedProposal.getEventName()
                                    + "' from " + submitter.getName()
                                    + " (" + college.getCollegeName() + " · " + resolvedDepartment + ") awaiting your approval.");
                } catch (Exception ignored) {
                }
            }
        }
        return convertToEventResponse(savedProposal);
    }

    @Transactional
    @CacheEvict(cacheNames = {"publishedEvents", "eventById"}, allEntries = true)
    public EventResponse createCollegeAdminProposal(EventRequest request, String email) {
        if (request == null) throw new IllegalArgumentException("Enter the event details");
        User admin = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Admin account not found"));
        if (!isApprovedAdminUser(admin) || admin.getCollege() == null || admin.getDepartment() == null || admin.getDepartment().isBlank()) throw new IllegalArgumentException("An approved college and department admin account is required");
        Organizer organizer = resolveOrCreateOrganizerForUser(admin, admin.getCollege().getCollegeName() + " — " + admin.getDepartment());
        request.setOrganizerId(organizer.getOrganizerId());
        EventResponse response = createEventWithApproval(request, email, "PENDING");
        Event event = eventRepository.findById(response.getEventId()).orElseThrow();
        event.setApprovalCollege(admin.getCollege());
        event.setApprovalDepartment(admin.getDepartment().trim());
        return convertToEventResponse(eventRepository.save(event));
    }

    @Transactional(readOnly = true)
    public List<EventResponse> getMyParticipantProposals(String email) {
        User student = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Student account not found"));
        return eventRepository.findByCreatedBy_UserIdOrderByCreatedAtDesc(student.getUserId()).stream().map(this::addSeatInformation).toList();
    }

    @Transactional(readOnly = true)
    public List<EventResponse> getScopedPendingEvents(String email) {
        User admin = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Admin account not found"));
        if (!isApprovedAdminUser(admin) || admin.getCollege() == null || admin.getDepartment() == null) throw new IllegalArgumentException("A scoped college and department admin account is required");
        return eventRepository.findByApprovalStatusIgnoreCaseAndApprovalCollege_CollegeIdAndApprovalDepartmentIgnoreCaseAndCreatedBy_UserIdNotOrderByCreatedAtAsc("PENDING", admin.getCollege().getCollegeId(), admin.getDepartment().trim(), admin.getUserId()).stream().map(this::addSeatInformation).toList();
    }

    @Transactional
    @CacheEvict(cacheNames = {"publishedEvents", "eventById"}, allEntries = true)
    public EventResponse reviewScopedEvent(Long eventId, boolean approve, String note, String email) {
        User admin = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Admin account not found"));
        Event event = eventRepository.findByIdForUpdate(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found"));
        if (!isSameCollegeAndDepartment(admin, event)) throw new IllegalArgumentException("This event is outside your college and department approval scope");
        return applyEventReview(event, approve, note);
    }

    private EventResponse createEventWithApproval(EventRequest request, String creatorEmail, String approvalStatus) {

        validateEventDetails(request);

        EventCategory category = eventCategoryRepository
                .findById(request.getCategoryId())
                .orElseThrow(() ->
                        new RuntimeException("Event category not found"));

        User creator = userRepository
                .findByEmail(creatorEmail)
                .orElseThrow(() ->
                        new RuntimeException("Event creator not found"));

        Organizer organizer = request.getOrganizerId() != null
                ? organizerRepository
                        .findById(request.getOrganizerId())
                        .orElseThrow(() ->
                                new RuntimeException("Organizer not found"))
                : resolveOrCreateOrganizerForUser(creator, "EventSphere Admin");

        Event event = new Event();

        event.setEventName(request.getEventName());
        event.setDescription(request.getDescription());
        event.setCategory(category);
        event.setOrganizer(organizer);
        event.setVenue(request.getVenue());
        event.setCapacity(request.getCapacity());
        event.setEventType(request.getEventType().toUpperCase());
        event.setRegistrationFee(request.getRegistrationFee());
        event.setUpiId(UpiIdValidator.normalizeForEventType(request.getEventType(), request.getUpiId()));
        event.setRegistrationStart(request.getRegistrationStart());
        event.setRegistrationEnd(request.getRegistrationEnd());

        event.setEventDate(request.getEventDate());
        event.setStartTime(request.getStartTime());
        event.setEndTime(request.getEndTime());

        event.setEventImage(request.getEventImage());
        event.setAllowGroupRegistration(Boolean.TRUE.equals(request.getAllowGroupRegistration()));
        event.setMaxGroupSize(request.getMaxGroupSize() != null && request.getMaxGroupSize() > 1 ? request.getMaxGroupSize() : 5);
        event.setOrganizerPhone(request.getOrganizerPhone() != null && !request.getOrganizerPhone().isBlank()
                ? request.getOrganizerPhone().trim()
                : organizer.getMobile());
        event.setEventStatus("UPCOMING");
        event.setApprovalStatus(approvalStatus);
        event.setCreatedBy(creator);
        event.setCreatedAt(LocalDateTime.now());
        event.setUpdatedAt(LocalDateTime.now());

        Event savedEvent = eventRepository.save(event);

        return convertToEventResponse(savedEvent);
    }

    // Get all events with seat availability
    @Transactional(readOnly = true)
    public List<EventResponse> getAllEvents() {

        return eventRepository.findAll()
                .stream()
                .map(event -> addSeatInformation(event))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EventResponse> getSystemAdminEvents() {
        return getSystemAdminEvents(null);
    }

    @Transactional(readOnly = true)
    public List<EventResponse> getSystemAdminEvents(String adminEmail) {
        User viewer = (adminEmail == null || adminEmail.isBlank())
                ? null
                : userRepository.findByEmail(adminEmail.trim().toLowerCase()).orElse(null);
        return eventRepository.findAll().stream()
                .filter(event -> {
                    boolean isScopedPending = event.getApprovalCollege() != null
                            && "PENDING".equalsIgnoreCase(event.getApprovalStatus());
                    return !isScopedPending || isSameCollegeAndDepartment(viewer, event);
                })
                .map(this::addSeatInformation)
                .toList();
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "publishedEvents")
    public List<EventResponse> getPublishedEvents() {
        return eventRepository.findByApprovalStatusIgnoreCaseAndEventStatusIgnoreCaseOrderByEventDateAsc("APPROVED", "UPCOMING")
                .stream().map(this::addSeatInformation).toList();
    }

    @Transactional(readOnly = true)
    public Page<EventResponse> getPublishedEvents(Pageable pageable) {
        return eventRepository.findByApprovalStatusIgnoreCaseAndEventStatusIgnoreCase("APPROVED", "UPCOMING", pageable)
                .map(this::addSeatInformation);
    }

    @Transactional(readOnly = true)
    public Page<EventResponse> searchPublishedEvents(String keyword, Pageable pageable) {
        String query = keyword == null ? "" : keyword.trim();
        return eventRepository.findByEventNameContainingIgnoreCaseAndApprovalStatusIgnoreCaseAndEventStatusIgnoreCase(
                query, "APPROVED", "UPCOMING", pageable).map(this::addSeatInformation);
    }

    @Transactional(readOnly = true)
    public List<EventResponse> getRecommendedEvents(String userEmail) {
        User user = (userEmail == null || userEmail.isBlank())
                ? null
                : userRepository.findByEmail(userEmail.trim().toLowerCase()).orElse(null);
        Long userCollegeId = user != null && user.getCollege() != null ? user.getCollege().getCollegeId() : null;
        java.util.Set<Long> preferredCategories = new java.util.HashSet<>();
        java.util.Set<Long> alreadyRegisteredEventIds = new java.util.HashSet<>();
        if (user != null) {
            for (Registration reg : registrationRepository.findByUser_UserId(user.getUserId())) {
                if (!"CANCELLED".equalsIgnoreCase(reg.getRegistrationStatus())) {
                    alreadyRegisteredEventIds.add(reg.getEvent().getEventId());
                    if (reg.getEvent().getCategory() != null) {
                        preferredCategories.add(reg.getEvent().getCategory().getCategoryId());
                    }
                }
            }
        }
        LocalDateTime now = LocalDateTime.now();
        return eventRepository.findByApprovalStatusIgnoreCaseAndEventStatusIgnoreCaseOrderByEventDateAsc("APPROVED", "UPCOMING")
                .stream()
                .filter(e -> !alreadyRegisteredEventIds.contains(e.getEventId()))
                .map(this::addSeatInformation)
                .sorted((a, b) -> Double.compare(
                        recommendationScore(b, userCollegeId, preferredCategories, now),
                        recommendationScore(a, userCollegeId, preferredCategories, now)))
                .limit(6)
                .toList();
    }

    private double recommendationScore(EventResponse ev, Long userCollegeId, java.util.Set<Long> preferredCategories, LocalDateTime now) {
        double score = 0;
        if (ev.getAvailableSeats() > 0) score += 20;
        if (ev.getRegistrationStart() != null && ev.getRegistrationEnd() != null
                && !now.isBefore(ev.getRegistrationStart()) && !now.isAfter(ev.getRegistrationEnd())) {
            score += 25;
        }
        if (ev.getCategoryId() != null && preferredCategories.contains(ev.getCategoryId())) {
            score += 30;
        }
        if (ev.getAverageRating() != null) {
            score += ev.getAverageRating() * 4;
        }
        if ("FREE".equalsIgnoreCase(ev.getEventType())) {
            score += 5;
        }
        if (userCollegeId != null && ev.getApprovalCollegeName() != null) {
            score += 8;
        }
        score += Math.min(15, ev.getRegisteredSeats());
        return score;
    }

    @Transactional(readOnly = true)
    public List<EventResponse> getOrganizerEvents(String email) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Organizer not found"));
        return eventRepository.findByCreatedBy_UserIdOrderByCreatedAtDesc(user.getUserId())
                .stream().map(this::addSeatInformation).toList();
    }

    @Transactional
    public EventResponse cancelOrganizerEvent(Long eventId, String email) {
        return cancelOrganizerEvent(eventId, email, "Cancelled by organizer");
    }

    @Transactional
    public EventResponse cancelOrganizerEvent(Long eventId, String email, String reason) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found"));
        User user = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Organizer not found"));
        if (!event.getCreatedBy().getUserId().equals(user.getUserId())) throw new IllegalArgumentException("You can only cancel events you created");
        return cancelEvent(eventId, reason != null && !reason.isBlank() ? reason : "Cancelled by organizer");
    }

    @Transactional
    public EventResponse updateOrganizerEvent(Long eventId, EventRequest request, String email) {
        Event existing = eventRepository.findById(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found"));
        User user = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Organizer not found"));
        if (!existing.getCreatedBy().getUserId().equals(user.getUserId())) throw new IllegalArgumentException("You can only edit events you created");
        Organizer organizer = organizerRepository.findByUser_UserId(user.getUserId()).orElseThrow(() -> new IllegalArgumentException("Organizer profile not found"));
        request.setOrganizerId(organizer.getOrganizerId());
        EventResponse response = updateEvent(eventId, request);
        Event updated = eventRepository.findById(eventId).orElseThrow();
        updated.setApprovalStatus("PENDING");
        updated.setApprovalNote(null);
        return convertToEventResponse(eventRepository.save(updated));
    }

    @Transactional
    public EventResponse reviewEvent(Long eventId, boolean approved, String note) {
        return reviewEvent(eventId, approved, note, null);
    }

    @Transactional
    @CacheEvict(cacheNames = {"publishedEvents", "eventById"}, allEntries = true)
    public EventResponse reviewEvent(Long eventId, boolean approved, String note, String adminEmail) {
        Event event = eventRepository.findByIdForUpdate(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found"));
        if (event.getApprovalCollege() != null) {
            User reviewer = adminEmail == null
                    ? null
                    : userRepository.findByEmail(adminEmail.trim().toLowerCase()).orElse(null);
            if (!isSameCollegeAndDepartment(reviewer, event)) {
                throw new IllegalArgumentException(
                        "Only an admin from " + event.getApprovalCollege().getCollegeName()
                                + " (" + event.getApprovalDepartment() + " department) can review this proposal");
            }
        }
        return applyEventReview(event, approved, note);
    }

    @Transactional
    @CacheEvict(cacheNames = {"publishedEvents", "eventById"}, allEntries = true)
    public EventResponse setAdminStatus(Long eventId, String status) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found"));
        String next = status == null ? "" : status.trim().toUpperCase();
        switch (next) {
            case "DRAFT" -> { event.setApprovalStatus("DRAFT"); event.setEventStatus("DRAFT"); }
            case "PENDING_APPROVAL" -> { event.setApprovalStatus("PENDING"); event.setEventStatus("PENDING_APPROVAL"); }
            case "APPROVED", "UPCOMING", "ONGOING", "COMPLETED" -> { event.setApprovalStatus("APPROVED"); event.setEventStatus(next); }
            case "REJECTED" -> { event.setApprovalStatus("REJECTED"); event.setEventStatus("REJECTED"); }
            case "CANCELLED" -> { return cancelEvent(eventId, "Cancelled by administrator"); }
            default -> throw new IllegalArgumentException("Unknown event status");
        }
        event.setUpdatedAt(LocalDateTime.now());
        return convertToEventResponse(eventRepository.save(event));
    }

    private EventResponse applyEventReview(Event event, boolean approved, String note) {
        Long eventId = event.getEventId();
        event.setApprovalStatus(approved ? "APPROVED" : "REJECTED");
        event.setApprovalNote(approved ? null : (note == null || note.isBlank() ? "Please update the event details and resubmit." : note.trim()));
        event.setUpdatedAt(LocalDateTime.now());
        Event saved = eventRepository.save(event);
        User organizerUser = saved.getOrganizer().getUser();
        if (organizerUser != null) {
            Notification notification = new Notification();
            notification.setUser(organizerUser);
            notification.setEvent(saved);
            notification.setNotificationType("EVENT_REVIEW");
            notification.setNotificationStatus("UNREAD");
            notification.setCreatedAt(LocalDateTime.now());
            notification.setMessage(approved
                    ? "Your event '" + saved.getEventName() + "' was approved and is now visible to students."
                    : "Your event '" + saved.getEventName() + "' needs changes: " + saved.getApprovalNote());
            notificationRepository.save(notification);
            notificationPushPublisher.publishAfterCommit(notification);
            try {
                emailService.sendEmail(organizerUser.getEmail(),
                        approved ? "Event approved - " + saved.getEventName() : "Event needs changes - " + saved.getEventName(),
                        notification.getMessage());
            } catch (Exception ex) {
                logger.error("Could not send event review email for event {}", eventId, ex);
            }
        }
        return convertToEventResponse(saved);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "eventById", key = "#eventId")
    public EventResponse getPublishedEventById(Long eventId) {
        Event event = eventRepository.findById(eventId).orElseThrow(() -> new IllegalArgumentException("Event not found"));
        if (!"APPROVED".equalsIgnoreCase(event.getApprovalStatus()) || !"UPCOMING".equalsIgnoreCase(event.getEventStatus())) {
            throw new IllegalArgumentException("This event is not available");
        }
        return addSeatInformation(event);
    }

    // Get event by ID
    @Transactional(readOnly = true)
    public EventResponse getEventById(Long eventId) {

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Event not found with ID: " + eventId));

        return addSeatInformation(event);
    }

    // Search events by name
    @Transactional(readOnly = true)
    public List<EventResponse> searchEvents(String keyword) {

        if (keyword == null || keyword.isBlank()) {
            return getAllEvents();
        }

        return eventRepository
                .findByEventNameContainingIgnoreCase(keyword.trim())
                .stream()
                .map(event -> addSeatInformation(event))
                .toList();
    }

    // Update an event and notify participants when actual event details change
    @Transactional
    @CacheEvict(cacheNames = {"publishedEvents", "eventById"}, allEntries = true)
    public EventResponse updateEvent(
            Long eventId,
            EventRequest request) {

        validateEventDetails(request);

        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Event not found with ID: " + eventId));

        EventCategory category = eventCategoryRepository
                .findById(request.getCategoryId())
                .orElseThrow(() ->
                        new RuntimeException("Event category not found"));

        Organizer organizer = request.getOrganizerId() != null
                ? organizerRepository
                        .findById(request.getOrganizerId())
                        .orElseThrow(() ->
                                new RuntimeException("Organizer not found"))
                : event.getOrganizer();

        boolean paymentTermsChanged =
                !event.getEventType().equalsIgnoreCase(request.getEventType())
                || event.getRegistrationFee().compareTo(request.getRegistrationFee()) != 0;
        if (paymentTermsChanged
                && (!registrationRepository
                        .findByEvent_EventIdAndRegistrationStatus(eventId, "REGISTERED").isEmpty()
                    || !registrationRepository
                        .findByEvent_EventIdAndRegistrationStatus(eventId, "PAYMENT_PENDING").isEmpty())) {
            throw new IllegalArgumentException(
                    "Event type or fee cannot change after registrations have started");
        }

        long occupiedSeats = registrationRepository
                .countByEvent_EventIdAndRegistrationStatus(eventId, "REGISTERED")
                + registrationRepository
                        .countByEvent_EventIdAndRegistrationStatusAndRegistrationDateAfter(
                                eventId, "PAYMENT_PENDING",
                                LocalDateTime.now().minusMinutes(PENDING_PAYMENT_MINUTES));
        if (request.getCapacity() < occupiedSeats) {
            throw new IllegalArgumentException(
                    "Capacity cannot be lower than registered participants and active payment reservations");
        }

        // Detect changes to actual event details only.
        boolean eventDetailsChanged =
                !Objects.equals(
                        event.getEventName(),
                        request.getEventName())
                || !Objects.equals(
                        event.getVenue(),
                        request.getVenue())
                || !Objects.equals(
                        event.getEventDate(),
                        request.getEventDate())
                || !Objects.equals(
                        event.getStartTime(),
                        request.getStartTime())
                || !Objects.equals(
                        event.getEndTime(),
                        request.getEndTime());

        // Update event information.
        event.setEventName(request.getEventName());
        event.setDescription(request.getDescription());
        event.setCategory(category);
        event.setOrganizer(organizer);
        event.setVenue(request.getVenue());
        event.setCapacity(request.getCapacity());
        event.setEventType(request.getEventType().toUpperCase());
        event.setRegistrationFee(request.getRegistrationFee());
        event.setUpiId(UpiIdValidator.normalizeForEventType(request.getEventType(), request.getUpiId()));

        // Registration dates do not trigger rescheduling emails.
        event.setRegistrationStart(request.getRegistrationStart());
        event.setRegistrationEnd(request.getRegistrationEnd());

        // Actual event schedule.
        event.setEventDate(request.getEventDate());
        event.setStartTime(request.getStartTime());
        event.setEndTime(request.getEndTime());

        event.setEventImage(request.getEventImage());
        if (request.getAllowGroupRegistration() != null) {
            event.setAllowGroupRegistration(request.getAllowGroupRegistration());
        }
        if (request.getMaxGroupSize() != null && request.getMaxGroupSize() > 1) {
            event.setMaxGroupSize(request.getMaxGroupSize());
        }
        if (request.getOrganizerPhone() != null && !request.getOrganizerPhone().isBlank()) {
            event.setOrganizerPhone(request.getOrganizerPhone().trim());
        }
        event.setUpdatedAt(LocalDateTime.now());

        Event updatedEvent = eventRepository.save(event);

        // Notify only active registrations if actual details changed.
        if (eventDetailsChanged) {

            List<Registration> registrations =
                    registrationRepository
                            .findByEvent_EventIdAndRegistrationStatus(
                                    eventId,
                                    "REGISTERED");

            for (Registration registration : registrations) {

                User participant = registration.getUser();

                try {
                    emailService.sendEventRescheduledEmail(
                            participant.getEmail(),
                            participant.getName(),
                            updatedEvent.getEventName(),
                            updatedEvent.getVenue(),
                            updatedEvent.getEventDate() == null
                                    ? "Not specified"
                                    : updatedEvent.getEventDate().toString(),
                            updatedEvent.getStartTime() == null
                                    ? "Not specified"
                                    : updatedEvent.getStartTime().toString(),
                            updatedEvent.getEndTime() == null
                                    ? "Not specified"
                                    : updatedEvent.getEndTime().toString()
                    );

                } catch (Exception exception) {
                    logger.error(
                            "Failed to send rescheduling email for event ID {} "
                                    + "to participant {}",
                            eventId,
                            participant.getEmail(),
                            exception);
                }
            }
        }

        return addSeatInformation(updatedEvent);
    }

    // Cancel an event, cancel active registrations, and create eligible refund requests.
    @Transactional
    public EventResponse cancelEvent(Long eventId) {
        return cancelEvent(eventId, "Event cancelled by administration.");
    }

    @Transactional
    public EventResponse cancelEvent(Long eventId, String reason) {

        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Event not found with ID: " + eventId));

        if ("CANCELLED".equalsIgnoreCase(event.getEventStatus())) {
            throw new IllegalArgumentException(
                    "This event is already cancelled");
        }

        event.setEventStatus("CANCELLED");
        if (reason != null && !reason.isBlank()) {
            event.setCancellationReason(reason.trim());
        }
        event.setUpdatedAt(LocalDateTime.now());
        Event cancelledEvent = eventRepository.save(event);

        List<Registration> registrations =
                registrationRepository
                        .findByEvent_EventIdAndRegistrationStatus(
                                eventId, "REGISTERED");

        for (Registration registration : registrations) {
            User participant = registration.getUser();

            // Cancel the participant's active registration.
            registration.setRegistrationStatus("CANCELLED");
            registrationRepository.save(registration);

            // Only successful payments are eligible for a refund request.
            List<Payment> payments = paymentRepository
                    .findByRegistration_RegistrationId(
                            registration.getRegistrationId());

            for (Payment payment : payments) {
                String paymentStatus = payment.getPaymentStatus();
                String refundStatus = payment.getRefundStatus();

                if ("SUCCESS".equalsIgnoreCase(paymentStatus)
                        && (refundStatus == null
                        || "NOT_REQUESTED".equalsIgnoreCase(refundStatus))) {

                    payment.setRefundStatus("REQUESTED");
                    payment.setRefundAmount(payment.getAmount());
                    payment.setRefundRequestedAt(LocalDateTime.now());
                    payment.setRefundDate(null);
                    payment.setRefundTransactionId(null);
                    payment.setRefundReason(
                            "Automatically requested because the event was cancelled by the admin.");
                    paymentRepository.save(payment);

                    createEventNotification(
                            participant,
                            cancelledEvent,
                            "REFUND",
                            "A refund request for ₹" + payment.getAmount()
                                    + " has been created because the event '"
                                    + cancelledEvent.getEventName()
                                    + "' was cancelled. The refund is awaiting admin processing.");
                }
            }

            // Always notify the participant about event cancellation.
            createEventNotification(
                    participant,
                    cancelledEvent,
                    "EVENT_CANCELLATION",
                    "The event '" + cancelledEvent.getEventName()
                            + "' has been cancelled by the admin. Your registration has also been cancelled.");

            try {
                emailService.sendEventCancellationEmail(
                        participant.getEmail(),
                        participant.getName(),
                        cancelledEvent.getEventName());
            } catch (Exception exception) {
                // Do not undo event cancellation because an email failed.
                logger.error(
                        "Event {} was cancelled, but the cancellation email failed for {}",
                        eventId,
                        participant.getEmail(),
                        exception);
            }
        }

        List<Registration> pendingRegistrations = registrationRepository
                .findByEvent_EventIdAndRegistrationStatus(eventId, "PAYMENT_PENDING");
        for (Registration registration : pendingRegistrations) {
            registration.setRegistrationStatus("CANCELLED");
            registrationRepository.save(registration);

            for (Payment payment : paymentRepository.findByRegistration_RegistrationId(
                    registration.getRegistrationId())) {
                if ("PENDING".equalsIgnoreCase(payment.getPaymentStatus())) {
                    payment.setPaymentStatus("FAILED");
                    paymentRepository.save(payment);
                }
            }

            User participant = registration.getUser();
            createEventNotification(participant, cancelledEvent, "EVENT_CANCELLATION",
                    "The event '" + cancelledEvent.getEventName()
                            + "' was cancelled before your payment registration was confirmed.");
        }

        return addSeatInformation(cancelledEvent);
    }

    private void createEventNotification(
            User participant,
            Event event,
            String type,
            String message) {

        Notification notification = new Notification();
        notification.setUser(participant);
        notification.setEvent(event);
        notification.setNotificationType(type);
        notification.setMessage(message);
        notification.setNotificationStatus("UNREAD");
        notification.setCreatedAt(LocalDateTime.now());
        notificationRepository.save(notification);
        notificationPushPublisher.publishAfterCommit(notification);
    }

    // Validate event details
    private void validateEventDetails(EventRequest request) {

        if (request.getEventName() == null
                || request.getEventName().isBlank()) {
            throw new IllegalArgumentException(
                    "Event name cannot be empty");
        }

        if (request.getCategoryId() == null) {
            throw new IllegalArgumentException(
                    "Event category is required");
        }

        if (request.getCapacity() == null
                || request.getCapacity() <= 0) {
            throw new IllegalArgumentException(
                    "Event capacity must be greater than zero");
        }

        BigDecimal fee = request.getRegistrationFee();

        if (fee == null || fee.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Registration fee cannot be negative");
        }

        if (request.getRegistrationStart() == null
                || request.getRegistrationEnd() == null) {
            throw new IllegalArgumentException(
                    "Registration start and end dates are required");
        }

        if (!request.getRegistrationEnd()
                .isAfter(request.getRegistrationStart())) {
            throw new IllegalArgumentException(
                    "Registration end must be after registration start");
        }

        if (request.getEventType() == null
                || (!request.getEventType().equalsIgnoreCase("FREE")
                && !request.getEventType().equalsIgnoreCase("PAID"))) {
            throw new IllegalArgumentException(
                    "Event type must be FREE or PAID");
        }

        if (request.getEventType().equalsIgnoreCase("FREE")
                && fee.compareTo(BigDecimal.ZERO) != 0) {
            throw new IllegalArgumentException(
                    "Free events must have a registration fee of zero");
        }

        if (request.getEventType().equalsIgnoreCase("PAID")
                && fee.compareTo(BigDecimal.ONE) < 0) {
            throw new IllegalArgumentException(
                    "Paid event fees must be at least INR 1.00");
        }

        UpiIdValidator.normalizeForEventType(request.getEventType(), request.getUpiId());

        if (request.getEventDate() != null
                && request.getStartTime() != null
                && request.getEndTime() != null
                && !request.getEndTime().isAfter(request.getStartTime())) {
            throw new IllegalArgumentException(
                    "Event end time must be after start time");
        }
    }

    // Convert Event entity to EventResponse DTO
    private EventResponse convertToEventResponse(Event event) {

        EventResponse response = new EventResponse(
                event.getEventId(),
                event.getEventName(),
                event.getDescription(),
                event.getVenue(),
                event.getCapacity(),
                event.getEventType(),
                event.getRegistrationFee(),
                event.getRegistrationStart(),
                event.getRegistrationEnd(),
                event.getEventStatus(),
                event.getEventImage(),
                event.getCreatedAt(),
                event.getUpdatedAt(),
                event.getCategory().getCategoryId(),
                event.getCategory().getCategoryName(),
                event.getOrganizer().getOrganizerId(),
                event.getOrganizer().getOrganizerName(),
                event.getCreatedBy().getUserId(),
                event.getCreatedBy().getName()
        );

        response.setUpiId(event.getUpiId());

        response.setEventDate(event.getEventDate());
        response.setStartTime(event.getStartTime());
        response.setEndTime(event.getEndTime());
        response.setAllowGroupRegistration(Boolean.TRUE.equals(event.getAllowGroupRegistration()));
        response.setMaxGroupSize(event.getMaxGroupSize() != null ? event.getMaxGroupSize() : 5);
        response.setOrganizerPhone(event.getOrganizerPhone() != null && !event.getOrganizerPhone().isBlank()
                ? event.getOrganizerPhone()
                : event.getOrganizer().getMobile());
        response.setCancellationReason(event.getCancellationReason());
        response.setApprovalStatus(event.getApprovalStatus());
        response.setApprovalNote(event.getApprovalNote());
        response.setApprovalCollegeName(event.getApprovalCollege() == null ? null : event.getApprovalCollege().getCollegeName());
        response.setApprovalDepartment(event.getApprovalDepartment());

        return response;
    }

    // Add registered and available seat information
    private EventResponse addSeatInformation(Event event) {

        EventResponse response = convertToEventResponse(event);

        long registeredSeats =
                registrationRepository
                        .countByEvent_EventIdAndRegistrationStatus(
                                event.getEventId(),
                                "REGISTERED");

        long activePendingSeats = registrationRepository
                .countByEvent_EventIdAndRegistrationStatusAndRegistrationDateAfter(
                        event.getEventId(),
                        "PAYMENT_PENDING",
                        LocalDateTime.now().minusMinutes(PENDING_PAYMENT_MINUTES));

        long availableSeats = Math.max(
                0L,
                (long) event.getCapacity() - registeredSeats - activePendingSeats);

        response.setRegisteredSeats(registeredSeats);
        response.setAvailableSeats(availableSeats);

        var reviews = feedbackRepository.findByEvent_EventIdOrderByCreatedAtDesc(event.getEventId());
        response.setTotalReviews(reviews.size());
        if (!reviews.isEmpty()) {
            double avg = reviews.stream()
                    .mapToInt(r -> r.getRating() == null ? 0 : r.getRating())
                    .average()
                    .orElse(0.0);
            response.setAverageRating(Math.round(avg * 10.0) / 10.0);
        }

        return response;
    }

    // Filter events by category and/or event type
    @Transactional(readOnly = true)
    public List<EventResponse> filterEvents(
            Long categoryId,
            String eventType) {

        List<Event> events;

        if (categoryId != null
                && eventType != null
                && !eventType.isBlank()) {

            events = eventRepository
                    .findByCategory_CategoryIdAndEventTypeIgnoreCase(
                            categoryId,
                            eventType.trim());

        } else if (categoryId != null) {

            events = eventRepository
                    .findByCategory_CategoryId(categoryId);

        } else if (eventType != null && !eventType.isBlank()) {

            events = eventRepository
                    .findByEventTypeIgnoreCase(eventType.trim());

        } else {
            return getAllEvents();
        }

        return events.stream()
                .map(event -> addSeatInformation(event))
                .toList();
    }
}
