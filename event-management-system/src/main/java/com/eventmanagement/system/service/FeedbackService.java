package com.eventmanagement.system.service;

import com.eventmanagement.system.dto.FeedbackRequest;
import com.eventmanagement.system.dto.FeedbackResponse;
import com.eventmanagement.system.entity.Event;
import com.eventmanagement.system.entity.Feedback;
import com.eventmanagement.system.entity.Registration;
import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.repository.EventRepository;
import com.eventmanagement.system.repository.FeedbackRepository;
import com.eventmanagement.system.repository.RegistrationRepository;
import com.eventmanagement.system.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final RegistrationRepository registrationRepository;

    public FeedbackService(
            FeedbackRepository feedbackRepository,
            EventRepository eventRepository,
            UserRepository userRepository,
            RegistrationRepository registrationRepository) {
        this.feedbackRepository = feedbackRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.registrationRepository = registrationRepository;
    }

    @Transactional
    public FeedbackResponse submitFeedback(FeedbackRequest request, String email) {
        if (request == null || request.getEventId() == null) {
            throw new IllegalArgumentException("Event ID is required");
        }
        if (request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5 stars");
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Event event = eventRepository.findById(request.getEventId())
                .orElseThrow(() -> new RuntimeException("Event not found"));

        // Only participants with verified registrations can submit feedback
        Registration registration = registrationRepository
                .findByUser_UserIdAndEvent_EventId(user.getUserId(), event.getEventId())
                .orElseThrow(() -> new IllegalArgumentException("Only participants who registered for this event can submit reviews"));

        if (!"REGISTERED".equalsIgnoreCase(registration.getRegistrationStatus())) {
            throw new IllegalArgumentException("Feedback can only be submitted for active confirmed registrations");
        }

        if (feedbackRepository.existsByUser_UserIdAndEvent_EventId(user.getUserId(), event.getEventId())) {
            throw new IllegalArgumentException("You have already submitted feedback for this event");
        }

        Feedback feedback = new Feedback();
        feedback.setUser(user);
        feedback.setEvent(event);
        feedback.setRating(request.getRating());
        feedback.setOrganizationRating(request.getOrganizationRating() != null ? request.getOrganizationRating() : request.getRating());
        feedback.setSpeakerRating(request.getSpeakerRating() != null ? request.getSpeakerRating() : request.getRating());
        feedback.setFacilitiesRating(request.getFacilitiesRating() != null ? request.getFacilitiesRating() : request.getRating());
        feedback.setComment(request.getComment() != null ? request.getComment().trim() : "");

        Feedback saved = feedbackRepository.save(feedback);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponse> getEventFeedback(Long eventId) {
        return feedbackRepository.findByEvent_EventIdOrderByCreatedAtDesc(eventId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponse> getAllFeedback() {
        return feedbackRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private FeedbackResponse toResponse(Feedback f) {
        return new FeedbackResponse(
                f.getFeedbackId(),
                f.getEvent().getEventId(),
                f.getEvent().getEventName(),
                f.getUser().getUserId(),
                f.getUser().getName(),
                f.getUser().getCollege() != null ? f.getUser().getCollege().getCollegeName() : null,
                f.getRating(),
                f.getOrganizationRating(),
                f.getSpeakerRating(),
                f.getFacilitiesRating(),
                f.getComment(),
                f.getCreatedAt()
        );
    }
}
