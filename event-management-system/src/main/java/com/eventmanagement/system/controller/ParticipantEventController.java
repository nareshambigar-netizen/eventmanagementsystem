package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.EventResponse;
import com.eventmanagement.system.service.EventService;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/participant/events")
public class ParticipantEventController {

    private final EventService eventService;

    public ParticipantEventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    public List<EventResponse> getAllEvents() {
        return eventService.getAllEvents();
    }@GetMapping("/search")
public List<EventResponse> searchEvents(
        @org.springframework.web.bind.annotation.RequestParam
        String keyword) {

    return eventService.searchEvents(keyword);
}@GetMapping("/filter")
public List<EventResponse> filterEvents(
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) String eventType) {

    return eventService.filterEvents(categoryId, eventType);
}
}