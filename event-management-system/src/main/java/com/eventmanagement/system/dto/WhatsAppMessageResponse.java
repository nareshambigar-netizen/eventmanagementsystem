package com.eventmanagement.system.dto;

import java.time.LocalDateTime;

public record WhatsAppMessageResponse(Long id, String providerMessageId, String direction, String senderPhone,
                                      String recipientPhone, String messageType, String content,
                                      String deliveryStatus, LocalDateTime providerTimestamp, LocalDateTime receivedAt) {}
