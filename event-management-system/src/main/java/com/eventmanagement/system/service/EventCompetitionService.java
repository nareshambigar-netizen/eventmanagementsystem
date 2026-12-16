package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.CompetitionResult;
import com.eventmanagement.system.entity.CompetitionRound;
import com.eventmanagement.system.entity.Event;
import com.eventmanagement.system.repository.CompetitionResultRepository;
import com.eventmanagement.system.repository.CompetitionRoundRepository;
import com.eventmanagement.system.repository.EventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EventCompetitionService {

    private final EventRepository eventRepository;
    private final CompetitionRoundRepository roundRepository;
    private final CompetitionResultRepository resultRepository;

    public EventCompetitionService(
            EventRepository eventRepository,
            CompetitionRoundRepository roundRepository,
            CompetitionResultRepository resultRepository) {
        this.eventRepository = eventRepository;
        this.roundRepository = roundRepository;
        this.resultRepository = resultRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCompetitionDetails(Long eventId) {
        List<Map<String, Object>> rounds = roundRepository
                .findByEvent_EventIdOrderByRoundNumberAscIdAsc(eventId)
                .stream()
                .map(this::toRoundMap)
                .toList();
        List<Map<String, Object>> results = resultRepository
                .findByEvent_EventIdOrderByRankPositionAscIdAsc(eventId)
                .stream()
                .map(this::toResultMap)
                .toList();
        return Map.of("rounds", rounds, "results", results);
    }

    @Transactional
    public Map<String, Object> addRound(Long eventId, RoundRequest req) {
        if (req == null || req.title() == null || req.title().isBlank()) {
            throw new IllegalArgumentException("Round title is required");
        }
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found"));
        CompetitionRound round = new CompetitionRound();
        round.setEvent(event);
        round.setRoundNumber(req.roundNumber() != null && req.roundNumber() > 0 ? req.roundNumber() : 1);
        round.setTitle(req.title().trim());
        round.setDescription(req.description() != null ? req.description().trim() : null);
        round.setStartTime(req.startTime());
        round.setEndTime(req.endTime());
        round.setVenue(req.venue());
        round.setStatus(normalizeRoundStatus(req.status()));
        return toRoundMap(roundRepository.save(round));
    }

    @Transactional
    public Map<String, Object> updateRoundStatus(Long eventId, Long roundId, String status) {
        CompetitionRound round = roundRepository.findById(roundId)
                .orElseThrow(() -> new IllegalArgumentException("Round not found"));
        if (!round.getEvent().getEventId().equals(eventId)) {
            throw new IllegalArgumentException("Round does not belong to this event");
        }
        round.setStatus(normalizeRoundStatus(status));
        return toRoundMap(roundRepository.save(round));
    }

    @Transactional
    public void deleteRound(Long eventId, Long roundId) {
        CompetitionRound round = roundRepository.findById(roundId)
                .orElseThrow(() -> new IllegalArgumentException("Round not found"));
        if (!round.getEvent().getEventId().equals(eventId)) {
            throw new IllegalArgumentException("Round does not belong to this event");
        }
        roundRepository.delete(round);
    }

    @Transactional
    public Map<String, Object> addResult(Long eventId, ResultRequest req) {
        if (req == null || req.participantName() == null || req.participantName().isBlank()) {
            throw new IllegalArgumentException("Participant or team name is required");
        }
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found"));
        CompetitionResult result = new CompetitionResult();
        result.setEvent(event);
        result.setRankPosition(req.rankPosition() != null && req.rankPosition() > 0 ? req.rankPosition() : 1);
        result.setParticipantName(req.participantName().trim());
        result.setTeamName(req.teamName() != null && !req.teamName().isBlank() ? req.teamName().trim() : null);
        result.setScore(req.score() != null ? req.score().trim() : null);
        result.setAwardBadge(req.awardBadge() != null && !req.awardBadge().isBlank() ? req.awardBadge().trim() : "Winner");
        result.setRemarks(req.remarks() != null ? req.remarks().trim() : null);
        return toResultMap(resultRepository.save(result));
    }

    @Transactional
    public void deleteResult(Long eventId, Long resultId) {
        CompetitionResult result = resultRepository.findById(resultId)
                .orElseThrow(() -> new IllegalArgumentException("Result not found"));
        if (!result.getEvent().getEventId().equals(eventId)) {
            throw new IllegalArgumentException("Result does not belong to this event");
        }
        resultRepository.delete(result);
    }

    private static String normalizeRoundStatus(String status) {
        if (status == null) return "UPCOMING";
        String upper = status.trim().toUpperCase();
        return switch (upper) {
            case "LIVE", "COMPLETED", "UPCOMING" -> upper;
            default -> "UPCOMING";
        };
    }

    private Map<String, Object> toRoundMap(CompetitionRound r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("roundNumber", r.getRoundNumber());
        m.put("title", r.getTitle());
        m.put("description", r.getDescription());
        m.put("startTime", r.getStartTime());
        m.put("endTime", r.getEndTime());
        m.put("venue", r.getVenue());
        m.put("status", r.getStatus());
        return m;
    }

    private Map<String, Object> toResultMap(CompetitionResult r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("rankPosition", r.getRankPosition());
        m.put("participantName", r.getParticipantName());
        m.put("teamName", r.getTeamName());
        m.put("score", r.getScore());
        m.put("awardBadge", r.getAwardBadge());
        m.put("remarks", r.getRemarks());
        return m;
    }

    public record RoundRequest(Integer roundNumber, String title, String description, String startTime, String endTime, String venue, String status) {}
    public record ResultRequest(Integer rankPosition, String participantName, String teamName, String score, String awardBadge, String remarks) {}
}
