package com.eventmanagement.system.dto;

public class EventAvailabilityResponse {

    private Long eventId;
    private String eventName;
    private int totalSeats;
    private long registeredSeats;
    private long availableSeats;

    public EventAvailabilityResponse(
            Long eventId,
            String eventName,
            int totalSeats,
            long registeredSeats,
            long availableSeats) {

        this.eventId = eventId;
        this.eventName = eventName;
        this.totalSeats = totalSeats;
        this.registeredSeats = registeredSeats;
        this.availableSeats = availableSeats;
    }

    public Long getEventId() {
        return eventId;
    }

    public String getEventName() {
        return eventName;
    }

    public int getTotalSeats() {
        return totalSeats;
    }

    public long getRegisteredSeats() {
        return registeredSeats;
    }

    public long getAvailableSeats() {
        return availableSeats;
    }
}