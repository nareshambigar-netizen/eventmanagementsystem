package com.eventmanagement.system.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "whatsapp_message", uniqueConstraints = @UniqueConstraint(name = "uk_whatsapp_provider_message", columnNames = "provider_message_id"))
public class WhatsAppMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "provider_message_id", nullable = false, length = 160)
    private String providerMessageId;
    @Column(nullable = false, length = 16)
    private String direction;
    @Column(length = 24)
    private String senderPhone;
    @Column(length = 24)
    private String recipientPhone;
    @Column(length = 24)
    private String messageType;
    @Column(columnDefinition = "TEXT")
    private String content;
    @Column(length = 32)
    private String deliveryStatus;
    private LocalDateTime providerTimestamp;
    @Column(nullable = false)
    private LocalDateTime receivedAt;

    public Long getId() { return id; }
    public String getProviderMessageId() { return providerMessageId; }
    public void setProviderMessageId(String value) { providerMessageId = value; }
    public String getDirection() { return direction; }
    public void setDirection(String value) { direction = value; }
    public String getSenderPhone() { return senderPhone; }
    public void setSenderPhone(String value) { senderPhone = value; }
    public String getRecipientPhone() { return recipientPhone; }
    public void setRecipientPhone(String value) { recipientPhone = value; }
    public String getMessageType() { return messageType; }
    public void setMessageType(String value) { messageType = value; }
    public String getContent() { return content; }
    public void setContent(String value) { content = value; }
    public String getDeliveryStatus() { return deliveryStatus; }
    public void setDeliveryStatus(String value) { deliveryStatus = value; }
    public LocalDateTime getProviderTimestamp() { return providerTimestamp; }
    public void setProviderTimestamp(LocalDateTime value) { providerTimestamp = value; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime value) { receivedAt = value; }
}
