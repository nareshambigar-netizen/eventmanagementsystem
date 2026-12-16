package com.eventmanagement.system.dto;

public class FeedbackRequest {

    private Long eventId;
    private Integer rating;
    private Integer organizationRating;
    private Integer speakerRating;
    private Integer facilitiesRating;
    private String comment;

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public Integer getOrganizationRating() {
        return organizationRating;
    }

    public void setOrganizationRating(Integer organizationRating) {
        this.organizationRating = organizationRating;
    }

    public Integer getSpeakerRating() {
        return speakerRating;
    }

    public void setSpeakerRating(Integer speakerRating) {
        this.speakerRating = speakerRating;
    }

    public Integer getFacilitiesRating() {
        return facilitiesRating;
    }

    public void setFacilitiesRating(Integer facilitiesRating) {
        this.facilitiesRating = facilitiesRating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
