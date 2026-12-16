package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.Notification;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import java.util.Map;

@Component
public class NotificationPushPublisher {
    private final ApplicationEventPublisher events;
    private final FirebasePushService pushService;
    private final Msg91SmsService smsService;

    public NotificationPushPublisher(ApplicationEventPublisher events, FirebasePushService pushService, Msg91SmsService smsService) {
        this.events = events;
        this.pushService = pushService;
        this.smsService = smsService;
    }

    public void publishAfterCommit(Notification notification) {
        if (notification.getUser() == null) return;
        events.publishEvent(new PushRequested(notification.getUser().getUserId(),
                notification.getNotificationType(), notification.getMessage(),
                notification.getEvent() == null ? null : notification.getEvent().getEventId(),
                notification.getUser().getMobile()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void sendAfterCommit(PushRequested request) {
        try {
            String title = titleFor(request.type());
            String target = request.eventId() == null ? "/" : "/?event=" + request.eventId();
            String body = request.message() == null ? "Open EventSphere to view the latest update." : request.message();
            try {
                pushService.sendToUser(request.userId(), title, body, Map.of("type", safe(request.type()), "url", target));
            } catch (RuntimeException ignored) { }
            try {
                smsService.sendNotification(request.mobile(), body);
            } catch (RuntimeException ignored) { }
        } catch (RuntimeException ignored) {
            // Push is best-effort; saved in-app and email notices remain authoritative.
        }
    }

    private String titleFor(String type) {
        if (type == null) return "EventSphere update";
        return switch (type.toUpperCase()) {
            case "PAYMENT", "PAYMENT_SUCCESS" -> "Payment update";
            case "REFUND", "REFUND_UPDATE" -> "Refund update";
            case "REGISTRATION", "REGISTRATION_CONFIRMATION" -> "Registration confirmed";
            case "EVENT_CANCELLATION", "EVENT_CANCELLED" -> "Event update";
            case "EVENT_REVIEW" -> "Event review update";
            default -> "EventSphere update";
        };
    }

    private String safe(String value) { return value == null ? "ANNOUNCEMENT" : value; }
    public record PushRequested(Long userId, String type, String message, Long eventId, String mobile) {}
}
