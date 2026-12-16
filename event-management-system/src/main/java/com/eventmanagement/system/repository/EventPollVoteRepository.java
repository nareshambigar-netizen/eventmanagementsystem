package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.EventPollVote;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EventPollVoteRepository extends JpaRepository<EventPollVote, Long> {
    List<EventPollVote> findByPoll_Id(Long pollId);
    Optional<EventPollVote> findByPoll_IdAndUser_UserId(Long pollId, Long userId);
}
