package com.eventmanagement.system.service;

import com.eventmanagement.system.dto.WhatsAppMessageResponse;
import com.eventmanagement.system.entity.WhatsAppMessage;
import com.eventmanagement.system.repository.WhatsAppMessageRepository;
import com.eventmanagement.system.repository.UserRepository;
import com.eventmanagement.system.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

@Service
public class WhatsAppWebhookService {
    private final WhatsAppMessageRepository messages;
    private final ObjectMapper mapper;
    private final UserRepository users;
    private final String accessToken;
    private final String phoneNumberId;
    private final String graphVersion;
    private final String approvedTemplate;
    private final java.net.http.HttpClient http = java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build();

    public WhatsAppWebhookService(WhatsAppMessageRepository messages, UserRepository users, ObjectMapper mapper,
                                  @org.springframework.beans.factory.annotation.Value("${whatsapp.access-token:}") String accessToken,
                                  @org.springframework.beans.factory.annotation.Value("${whatsapp.phone-number-id:}") String phoneNumberId,
                                  @org.springframework.beans.factory.annotation.Value("${whatsapp.graph-api-version:v27.0}") String graphVersion,
                                  @org.springframework.beans.factory.annotation.Value("${whatsapp.event-template:}") String approvedTemplate) {
        this.messages = messages;
        this.users = users;
        this.mapper = mapper;
        this.accessToken = accessToken == null ? "" : accessToken.trim();
        this.phoneNumberId = phoneNumberId == null ? "" : phoneNumberId.trim();
        this.graphVersion = graphVersion == null ? "v27.0" : graphVersion.trim();
        this.approvedTemplate = approvedTemplate == null ? "" : approvedTemplate.trim();
    }

    @Transactional
    public void process(byte[] payload) {
        JsonNode entries;
        try {
            entries = mapper.readTree(payload).path("entry");
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid WhatsApp webhook payload");
        }
        for (JsonNode entry : entries) {
            for (JsonNode change : entry.path("changes")) {
                JsonNode value = change.path("value");
                String businessPhone = value.path("metadata").path("display_phone_number").asString("");
                for (JsonNode message : value.path("messages")) processInbound(message, businessPhone);
                for (JsonNode status : value.path("statuses")) processStatus(status, businessPhone);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<WhatsAppMessageResponse> latest() {
        return messages.findTop200ByOrderByReceivedAtDesc().stream().map(this::response).toList();
    }

    @Transactional
    public String sendApprovedEventTemplate(Long userId, String title, String body) {
        if (title == null || title.isBlank() || title.length() > 80 || body == null || body.isBlank() || body.length() > 800)
            throw new IllegalArgumentException("Enter a title (up to 80 characters) and message (up to 800 characters)");
        User user = users.findById(userId).orElseThrow(() -> new IllegalArgumentException("Student account not found"));
        if (!user.isWhatsappOptIn()) throw new IllegalArgumentException("This user has not opted in to WhatsApp event updates");
        if (!accessToken.isBlank() && phoneNumberId.matches("[0-9]{5,32}") && approvedTemplate.matches("[a-z0-9_]{3,128}") && graphVersion.matches("v[0-9]{1,2}\\.[0-9]{1,2}")) {
            // Ready to send only when a business-approved template and credentials are configured.
        } else throw new IllegalStateException("WhatsApp Cloud API credentials and approved event template are not configured");
        String mobile = user.getMobile() == null ? "" : user.getMobile().replaceAll("\\D", "");
        if (!mobile.matches("[6-9][0-9]{9}")) throw new IllegalArgumentException("The student's mobile number is invalid");
        try {
            Map<String, Object> payload = Map.of("messaging_product", "whatsapp", "to", "91" + mobile, "type", "template",
                    "template", Map.of("name", approvedTemplate, "language", Map.of("code", "en"), "components", List.of(
                            Map.of("type", "body", "parameters", List.of(Map.of("type", "text", "text", title.trim()), Map.of("type", "text", "text", body.trim()))))));
            String json = mapper.writeValueAsString(payload);
            String url = "https://graph.facebook.com/" + graphVersion + "/" + phoneNumberId + "/messages";
            java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).timeout(java.time.Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + accessToken).header("Content-Type", "application/json")
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(json)).build();
            java.net.http.HttpResponse<String> response = http.send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IllegalStateException("WhatsApp did not accept this message");
            String messageId = mapper.readTree(response.body()).path("messages").path(0).path("id").asString("");
            if (messageId.isBlank()) throw new IllegalStateException("WhatsApp did not return a message ID");
            WhatsAppMessage row = new WhatsAppMessage();
            row.setProviderMessageId(messageId); row.setDirection("OUTBOUND"); row.setSenderPhone(phoneNumberId);
            row.setRecipientPhone("91" + mobile); row.setMessageType("template"); row.setContent(title.trim() + "\n" + body.trim());
            row.setDeliveryStatus("accepted"); row.setReceivedAt(LocalDateTime.now(ZoneOffset.UTC)); messages.save(row);
            return messageId;
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("WhatsApp message delivery is temporarily unavailable");
        }
    }

    private void processInbound(JsonNode node, String businessPhone) {
        String providerId = node.path("id").asString("");
        if (providerId.isBlank()) return;
        WhatsAppMessage row = messages.findByProviderMessageId(providerId).orElseGet(WhatsAppMessage::new);
        if (row.getId() != null) return; // Meta retries webhooks; persist each inbound message once.
        String type = node.path("type").asString("unknown");
        String body = switch (type) {
            case "text" -> node.path("text").path("body").asString("");
            case "image", "video", "audio", "document", "sticker" -> "Received " + type + " message";
            case "button" -> node.path("button").path("text").asString("");
            case "interactive" -> node.path("interactive").path("button_reply").path("title").asString("");
            default -> "Received " + type + " message";
        };
        row.setProviderMessageId(providerId);
        row.setDirection("INBOUND");
        row.setSenderPhone(clean(node.path("from").asString(""), 24));
        row.setRecipientPhone(clean(businessPhone, 24));
        row.setMessageType(clean(type, 24));
        row.setContent(clean(body, 5000));
        row.setDeliveryStatus("RECEIVED");
        row.setProviderTimestamp(timestamp(node.path("timestamp").asString("")));
        row.setReceivedAt(LocalDateTime.now(ZoneOffset.UTC));
        messages.save(row);
    }

    private void processStatus(JsonNode node, String businessPhone) {
        String providerId = node.path("id").asString("");
        String status = node.path("status").asString("");
        if (providerId.isBlank() || status.isBlank()) return;
        WhatsAppMessage row = messages.findByProviderMessageId(providerId).orElseGet(WhatsAppMessage::new);
        row.setProviderMessageId(providerId);
        if (row.getDirection() == null) {
            row.setDirection("OUTBOUND");
            row.setSenderPhone(clean(businessPhone, 24));
            row.setRecipientPhone(clean(node.path("recipient_id").asString(""), 24));
            row.setMessageType("text");
            row.setContent("");
            row.setReceivedAt(LocalDateTime.now(ZoneOffset.UTC));
            row.setProviderTimestamp(timestamp(node.path("timestamp").asString("")));
        }
        row.setDeliveryStatus(clean(status, 32));
        messages.save(row);
    }

    private WhatsAppMessageResponse response(WhatsAppMessage row) {
        return new WhatsAppMessageResponse(row.getId(), row.getProviderMessageId(), row.getDirection(), row.getSenderPhone(),
                row.getRecipientPhone(), row.getMessageType(), row.getContent(), row.getDeliveryStatus(),
                row.getProviderTimestamp(), row.getReceivedAt());
    }

    private static LocalDateTime timestamp(String value) {
        try { return LocalDateTime.ofInstant(Instant.ofEpochSecond(Long.parseLong(value)), ZoneOffset.UTC); }
        catch (Exception ignored) { return null; }
    }

    private static String clean(String value, int max) {
        if (value == null) return "";
        String safe = value.trim();
        return safe.length() <= max ? safe : safe.substring(0, max);
    }
}
