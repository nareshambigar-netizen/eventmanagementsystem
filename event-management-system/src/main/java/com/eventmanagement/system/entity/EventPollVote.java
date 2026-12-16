package com.eventmanagement.system.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "event_poll_vote", uniqueConstraints = {
        @UniqueConstraint(name = "uk_poll_vote_user", columnNames = {"poll_id", "user_id"})
})
public class EventPollVote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "poll_id", nullable = false)
    private EventPoll poll;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private int optionIndex;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public EventPoll getPoll() { return poll; }
    public void setPoll(EventPoll poll) { this.poll = poll; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public int getOptionIndex() { return optionIndex; }
    public void setOptionIndex(int optionIndex) { this.optionIndex = optionIndex; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
