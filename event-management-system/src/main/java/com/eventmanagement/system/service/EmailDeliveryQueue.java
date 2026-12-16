package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.EmailDelivery;
import com.eventmanagement.system.repository.EmailDeliveryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Persists notifications independently so optional email failures cannot poison account transactions. */
@Service
public class EmailDeliveryQueue {
    private final EmailDeliveryRepository deliveries;
    private final EmailPayloadCipher payloadCipher;

    public EmailDeliveryQueue(EmailDeliveryRepository deliveries, EmailPayloadCipher payloadCipher) {
        this.deliveries = deliveries;
        this.payloadCipher = payloadCipher;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enqueue(String recipient, String subject, String message) {
        EmailDelivery delivery = new EmailDelivery();
        delivery.setRecipient(recipient.trim());
        delivery.setSubject(subject == null ? "EventSphere notification" : subject);
        delivery.setBody(payloadCipher.encrypt(message == null ? "" : message));
        delivery.setStatus("QUEUED");
        delivery.setNextAttemptAt(LocalDateTime.now());
        deliveries.save(delivery);
    }
}
