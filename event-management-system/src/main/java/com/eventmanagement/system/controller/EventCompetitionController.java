package com.eventmanagement.system.controller;

import com.eventmanagement.system.service.EventCompetitionService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class EventCompetitionController {

    private final EventCompetitionService competitionService;

    public EventCompetitionController(EventCompetitionService competitionService) {
        this.competitionService = competitionService;
    }

    @GetMapping("/api/events/{eventId}/competition")
    public Map<String, Object> getCompetition(@PathVariable Long eventId) {
        return competitionService.getCompetitionDetails(eventId);
    }

    @PostMapping("/api/admin/events/{eventId}/competition/rounds")
    public Map<String, Object> addRound(@PathVariable Long eventId, @RequestBody EventCompetitionService.RoundRequest request) {
        return competitionService.addRound(eventId, request);
    }

    @PutMapping("/api/admin/events/{eventId}/competition/rounds/{roundId}/status")
    public Map<String, Object> updateRoundStatus(
            @PathVariable Long eventId,
            @PathVariable Long roundId,
            @RequestBody Map<String, String> body) {
        return competitionService.updateRoundStatus(eventId, roundId, body.get("status"));
    }

    @DeleteMapping("/api/admin/events/{eventId}/competition/rounds/{roundId}")
    public void deleteRound(@PathVariable Long eventId, @PathVariable Long roundId) {
        competitionService.deleteRound(eventId, roundId);
    }

    @PostMapping("/api/admin/events/{eventId}/competition/results")
    public Map<String, Object> addResult(@PathVariable Long eventId, @RequestBody EventCompetitionService.ResultRequest request) {
        return competitionService.addResult(eventId, request);
    }

    @DeleteMapping("/api/admin/events/{eventId}/competition/results/{resultId}")
    public void deleteResult(@PathVariable Long eventId, @PathVariable Long resultId) {
        competitionService.deleteResult(eventId, resultId);
    }
}
