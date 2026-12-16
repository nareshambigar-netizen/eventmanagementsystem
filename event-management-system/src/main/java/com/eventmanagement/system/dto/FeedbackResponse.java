package com.eventmanagement.system.dto;

import java.time.LocalDateTime;

public class FeedbackResponse {

    private Long feedbackId;
    private Long eventId;
    private String eventName;
    private Long userId;
    private String userName;
    private String userCollege;
    private Integer rating;
    private Integer organizationRating;
    private Integer speakerRating;
    private Integer facilitiesRating;
    private String comment;
    private LocalDateTime createdAt;

    public FeedbackResponse(
            Long feedbackId,
            Long eventId,
            String eventName,
            Long userId,
            String userName,
            String userCollege,
            Integer rating,
            Integer organizationRating,
            Integer speakerRating,
            Integer facilitiesRating,
            String comment,
            LocalDateTime createdAt) {
        this.feedbackId = feedbackId;
        this.eventId = eventId;
        this.eventName = eventName;
        this.userId = userId;
        this.userName = userName;
        this.userCollege = userCollege;
        this.rating = rating;
        this.organizationRating = organizationRating;
        this.speakerRating = speakerRating;
        this.facilitiesRating = facilitiesRating;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public Long getFeedbackId() {
        return feedbackId;
    }

    public Long getEventId() {
        return eventId;
    }

    public String getEventName() {
        return eventName;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUserName() {
        return userName;
    }

    public String getUserCollege() {
        return userCollege;
    }

    public Integer getRating() {
        return rating;
    }

    public Integer getOrganizationRating() {
        return organizationRating;
    }

    public Integer getSpeakerRating() {
        return speakerRating;
    }

    public Integer getFacilitiesRating() {
        return facilitiesRating;
    }

    public String getComment() {
        return comment;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
