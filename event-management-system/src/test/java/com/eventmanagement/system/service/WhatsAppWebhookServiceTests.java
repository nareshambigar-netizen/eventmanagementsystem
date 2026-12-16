package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.WhatsAppMessage;
import com.eventmanagement.system.repository.WhatsAppMessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class WhatsAppWebhookServiceTests {
    @Autowired private WhatsAppMessageRepository repository;
    @Autowired private WhatsAppWebhookService service;

    @BeforeEach void clearMessages() { repository.deleteAll(); }

    @Test
    void persistsIncomingTextMessageWithoutStoringRawWebhook() {
        byte[] payload = ("""
                {"entry":[{"changes":[{"value":{"metadata":{"display_phone_number":"919999999999"},"messages":[{"id":"wamid.123","from":"919888888888","timestamp":"1760000000","type":"text","text":{"body":"Hello EventSphere"}}]}}]}]}
                """).getBytes(StandardCharsets.UTF_8);

        service.process(payload);

        WhatsAppMessage message = repository.findByProviderMessageId("wamid.123").orElseThrow();
        assertEquals("INBOUND", message.getDirection());
        assertEquals("919888888888", message.getSenderPhone());
        assertEquals("Hello EventSphere", message.getContent());
        assertEquals("RECEIVED", message.getDeliveryStatus());
        assertNotNull(message.getReceivedAt());
    }

    @Test
    void recordsOutboundDeliveryStatusUpdates() {
        byte[] payload = ("""
                {"entry":[{"changes":[{"value":{"metadata":{"display_phone_number":"919999999999"},"statuses":[{"id":"wamid.sent","status":"delivered","recipient_id":"919888888888","timestamp":"1760000000"}]}}]}]}
                """).getBytes(StandardCharsets.UTF_8);

        service.process(payload);

        WhatsAppMessage message = repository.findByProviderMessageId("wamid.sent").orElseThrow();
        assertEquals("OUTBOUND", message.getDirection());
        assertEquals("delivered", message.getDeliveryStatus());
        assertEquals("919888888888", message.getRecipientPhone());
    }

    @Test
    void rejectsMalformedPayload() {
        assertThrows(IllegalArgumentException.class, () -> service.process("not-json".getBytes(StandardCharsets.UTF_8)));
        assertEquals(0, repository.count());
    }
}
