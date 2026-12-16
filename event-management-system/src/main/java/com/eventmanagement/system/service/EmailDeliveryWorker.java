package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.EmailDelivery;
import com.eventmanagement.system.repository.EmailDeliveryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class EmailDeliveryWorker {
    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryWorker.class);
    private static final int MAX_ATTEMPTS = 5;
    private final EmailDeliveryRepository deliveries;
    private final JavaMailSender mailSender;
    private final EmailPayloadCipher payloadCipher;

    public EmailDeliveryWorker(EmailDeliveryRepository deliveries, JavaMailSender mailSender, EmailPayloadCipher payloadCipher) {
        this.deliveries = deliveries;
        this.mailSender = mailSender;
        this.payloadCipher = payloadCipher;
    }

    @Scheduled(fixedDelayString = "${app.notifications.email.poll-ms:10000}")
    public void deliverDueEmails() {
        LocalDateTime now = LocalDateTime.now();
        deliveries.recoverStale(now.minusMinutes(2), now);
        List<EmailDelivery> due = deliveries
                .findTop25ByStatusInAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
                        List.of("QUEUED", "RETRY"), now);
        for (EmailDelivery row : due) {
            if (deliveries.claim(row.getId(), LocalDateTime.now()) == 1) deliverClaimed(row.getId());
        }
    }

    private void deliverClaimed(Long id) {
        EmailDelivery row = deliveries.findById(id).orElse(null);
        if (row == null || !"PROCESSING".equals(row.getStatus())) return;
        try {
            SimpleMailMessage email = new SimpleMailMessage();
            email.setTo(row.getRecipient());
            email.setSubject(row.getSubject());
            email.setText(payloadCipher.decrypt(row.getBody()));
            mailSender.send(email);
            row.setStatus("SENT");
            row.setSentAt(LocalDateTime.now());
            row.setLastError(null);
        } catch (Exception ex) {
            int attempts = row.getAttempts() + 1;
            row.setAttempts(attempts);
            row.setLastError(safeError(ex));
            if (attempts >= MAX_ATTEMPTS) {
                row.setStatus("FAILED");
            } else {
                row.setStatus("RETRY");
                row.setNextAttemptAt(LocalDateTime.now().plusMinutes(retryDelayMinutes(attempts)));
            }
            log.warn("Email delivery {} failed (attempt {}).", id, attempts);
        }
        deliveries.save(row);
    }

    private int retryDelayMinutes(int attempt) { return switch (attempt) { case 1 -> 1; case 2 -> 5; case 3 -> 15; default -> 60; }; }
    private String safeError(Exception ex) {
        // Provider exceptions may echo SMTP configuration or credentials; keep only a short generic summary.
        return ex.getClass().getSimpleName() + ": delivery failed";
    }

    @Transactional(readOnly = true)
    public List<com.eventmanagement.system.dto.EmailDeliveryResponse> recent() {
        return deliveries.findTop100ByOrderByCreatedAtDesc().stream()
                .map(com.eventmanagement.system.dto.EmailDeliveryResponse::from).toList();
    }

    @Transactional
    public void retry(Long id) {
        EmailDelivery row = deliveries.findById(id).orElseThrow(() -> new IllegalArgumentException("Email delivery not found"));
        if (!"FAILED".equals(row.getStatus())) throw new IllegalStateException("Only failed deliveries can be retried");
        row.setStatus("RETRY");
        row.setNextAttemptAt(LocalDateTime.now());
        row.setAttempts(0);
        row.setLastError(null);
        deliveries.save(row);
    }
}
