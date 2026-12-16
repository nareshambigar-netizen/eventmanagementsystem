package com.eventmanagement.system.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "registration",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_registration_user_event",
            columnNames = {"user_id", "event_id"}
        )
    }
)
public class Registration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long registrationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(nullable = false)
    private LocalDateTime registrationDate;

    @Column(nullable = false, length = 30)
    private String registrationStatus;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Group registration support
    private Boolean isGroupRegistration = false;

    private String teamName;

    private Integer teamSize = 1;

    @Column(columnDefinition = "TEXT")
    private String teamMembers;

    @Column(length = 64, unique = true)
    private String ticketCode;

    @Column(length = 20)
    private String ticketStatus = "ACTIVE";

    private LocalDateTime checkedInAt;

    private Boolean reminderSent = false;

    @PrePersist
    protected void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        if (registrationDate == null) {
            registrationDate = now;
        }

        if (createdAt == null) {
            createdAt = now;
        }

        if (registrationStatus == null) {
            registrationStatus = "REGISTERED";
        }

        if (isGroupRegistration == null) {
            isGroupRegistration = false;
        }

        if (teamSize == null || teamSize < 1) {
            teamSize = 1;
        }

        if (ticketCode == null || ticketCode.isBlank()) {
            ticketCode = "ES-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        }

        if (ticketStatus == null || ticketStatus.isBlank()) {
            ticketStatus = "ACTIVE";
        }
    }

    public Long getRegistrationId() {
        return registrationId;
    }

    public void setRegistrationId(Long registrationId) {
        this.registrationId = registrationId;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Event getEvent() {
        return event;
    }

    public void setEvent(Event event) {
        this.event = event;
    }

    public LocalDateTime getRegistrationDate() {
        return registrationDate;
    }

    public void setRegistrationDate(LocalDateTime registrationDate) {
        this.registrationDate = registrationDate;
    }

    public String getRegistrationStatus() {
        return registrationStatus;
    }

    public void setRegistrationStatus(String registrationStatus) {
        this.registrationStatus = registrationStatus;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Boolean getIsGroupRegistration() {
        return isGroupRegistration;
    }

    public void setIsGroupRegistration(Boolean groupRegistration) {
        isGroupRegistration = groupRegistration;
    }

    public String getTeamName() {
        return teamName;
    }

    public void setTeamName(String teamName) {
        this.teamName = teamName;
    }

    public Integer getTeamSize() {
        return teamSize;
    }

    public void setTeamSize(Integer teamSize) {
        this.teamSize = teamSize;
    }

    public String getTeamMembers() {
        return teamMembers;
    }

    public void setTeamMembers(String teamMembers) {
        this.teamMembers = teamMembers;
    }

    public String getTicketCode() {
        return ticketCode;
    }

    public void setTicketCode(String ticketCode) {
        this.ticketCode = ticketCode;
    }

    public String getTicketStatus() { return ticketStatus == null ? "ACTIVE" : ticketStatus; }
    public void setTicketStatus(String ticketStatus) { this.ticketStatus = ticketStatus; }
    public LocalDateTime getCheckedInAt() { return checkedInAt; }
    public void setCheckedInAt(LocalDateTime checkedInAt) { this.checkedInAt = checkedInAt; }

    public Boolean getReminderSent() { return reminderSent; }
    public void setReminderSent(Boolean reminderSent) { this.reminderSent = reminderSent; }
}
