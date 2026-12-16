package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.WhatsAppMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;

public interface WhatsAppMessageRepository extends JpaRepository<WhatsAppMessage, Long> {
    Optional<WhatsAppMessage> findByProviderMessageId(String providerMessageId);
    List<WhatsAppMessage> findTop200ByOrderByReceivedAtDesc();
}
