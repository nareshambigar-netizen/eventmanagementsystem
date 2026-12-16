package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.Event;
import com.eventmanagement.system.repository.EventRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Automatically sends reminders to team members and registered participants for upcoming events starting within 24 hours. */
@Component
public class TeamReminderScheduler {

    private static final ZoneId APP_ZONE = ZoneId.of("Asia/Kolkata");
    private final EventRepository eventRepository;
    private final EventCollabService collabService;

    public TeamReminderScheduler(EventRepository eventRepository, EventCollabService collabService) {
        this.eventRepository = eventRepository;
        this.collabService = collabService;
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    public void sendUpcomingReminders() {
        try {
            LocalDate today = LocalDate.now(APP_ZONE);
            LocalDate tomorrow = today.plusDays(1);
            List<Event> upcoming = eventRepository
                    .findByApprovalStatusIgnoreCaseAndEventStatusIgnoreCaseOrderByEventDateAsc("APPROVED", "UPCOMING");
            for (Event event : upcoming) {
                if (event.getEventDate() != null
                        && !event.getEventDate().isBefore(today)
                        && !event.getEventDate().isAfter(tomorrow)) {
                    collabService.dispatchRemindersForEvent(event, false);
                }
            }
        } catch (Exception ignored) {
            // Background reminder sweep must never disrupt server operation.
        }
    }
}
