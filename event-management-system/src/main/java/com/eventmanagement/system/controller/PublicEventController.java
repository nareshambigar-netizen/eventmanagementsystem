package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.EventResponse;
import com.eventmanagement.system.service.EventService;
import com.eventmanagement.system.service.MediaCacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/events")
public class PublicEventController {
    private final EventService eventService;
    private final MediaCacheService mediaCacheService;

    public PublicEventController(EventService eventService) {
        this(eventService, null);
    }

    @Autowired
    public PublicEventController(EventService eventService, MediaCacheService mediaCacheService) {
        this.eventService = eventService;
        this.mediaCacheService = mediaCacheService;
    }

    @GetMapping
    public List<EventResponse> listPublished() {
        List<EventResponse> events = eventService.getPublishedEvents();
        prefetchEventImages(events);
        return events;
    }

    @GetMapping("/recommended")
    public List<EventResponse> recommended(Authentication authentication) {
        List<EventResponse> events = eventService.getRecommendedEvents(authentication != null ? authentication.getName() : null);
        prefetchEventImages(events);
        return events;
    }

    @GetMapping("/page")
    public Page<EventResponse> listPublishedPage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "9") int size) {
        Page<EventResponse> result = eventService.getPublishedEvents(createPageable(page, size));
        prefetchEventImages(result.getContent());
        return result;
    }

    @GetMapping("/search")
    public Page<EventResponse> searchPublishedPage(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "9") int size) {
        Page<EventResponse> result = eventService.searchPublishedEvents(keyword, createPageable(page, size));
        prefetchEventImages(result.getContent());
        return result;
    }

    private void prefetchEventImages(List<EventResponse> events) {
        if (mediaCacheService == null || events == null) return;
        mediaCacheService.prefetchUrls(events.stream()
                .map(EventResponse::getEventImage)
                .filter(url -> url != null && !url.isBlank())
                .toList());
    }

    static Pageable createPageable(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 30));
        return PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "eventDate"));
    }

    @GetMapping("/{eventId}")
    public EventResponse getPublished(@PathVariable Long eventId) { return eventService.getPublishedEventById(eventId); }
}
