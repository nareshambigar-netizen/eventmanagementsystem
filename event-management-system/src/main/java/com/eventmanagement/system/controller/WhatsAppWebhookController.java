
package com.eventmanagement.system.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.eventmanagement.system.service.WhatsAppWebhookService;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

@RestController
@RequestMapping("/api/whatsapp/webhook")
public class WhatsAppWebhookController {

    private static final Logger logger = LoggerFactory.getLogger(WhatsAppWebhookController.class);

    private final WhatsAppWebhookService webhookService;

    public WhatsAppWebhookController(WhatsAppWebhookService webhookService) { this.webhookService = webhookService; }

    @Value("${whatsapp.webhook.verify-token}")
    private String verifyToken;

    @Value("${whatsapp.app.secret}")
    private String appSecret;

    /**
     * Meta uses this GET endpoint to verify the webhook callback URL.
     */
    @GetMapping
    public ResponseEntity<String> verifyWebhook(

            @RequestParam(name = "hub.mode", required = false)
            String mode,

            @RequestParam(name = "hub.verify_token", required = false)
            String token,

            @RequestParam(name = "hub.challenge", required = false)
            String challenge
    ) {

        boolean tokenMatches =
                verifyToken != null
                && !verifyToken.isBlank()
                && token != null
                && MessageDigest.isEqual(
                        verifyToken.getBytes(StandardCharsets.UTF_8),
                        token.getBytes(StandardCharsets.UTF_8));

        if ("subscribe".equals(mode)
                && tokenMatches
                && challenge != null) {

            return ResponseEntity.ok()
                    .body(challenge);
        }

        logger.warn("WhatsApp webhook verification rejected (mode={}, tokenConfigured={})",
                mode, verifyToken != null && !verifyToken.isBlank());

        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body("Webhook verification failed");
    }

    /**
     * Meta sends incoming WhatsApp messages and status updates
     * through this POST endpoint.
     */
    @PostMapping(consumes = "application/json")
    public ResponseEntity<String> receiveWebhook(

            @RequestBody byte[] payload,

            @RequestHeader(
                    value = "X-Hub-Signature-256",
                    required = false
            )
            String signature
    ) {

        if (!isValidSignature(payload, signature)) {

            logger.warn("WhatsApp webhook event rejected because its signature was invalid");

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Invalid webhook signature");
        }

        logger.info("WhatsApp webhook event received ({} bytes)", payload.length);

        try {
            webhookService.process(payload);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body("Invalid WhatsApp webhook payload");
        }

        return ResponseEntity.ok("EVENT_RECEIVED");
    }

    /**
     * Validates Meta's X-Hub-Signature-256 header.
     */
    private boolean isValidSignature(
            byte[] payload,
            String signature
    ) {

        try {

            if (signature == null
                    || !signature.startsWith("sha256=")
                    || appSecret == null
                    || appSecret.isBlank()) {

                return false;
            }

            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec secretKey = new SecretKeySpec(
                    appSecret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );

            mac.init(secretKey);

            byte[] calculatedHash = mac.doFinal(payload);

            String calculatedSignature =
                    "sha256=" + HexFormat.of().formatHex(calculatedHash);

            return MessageDigest.isEqual(
                    calculatedSignature.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8)
            );

        } catch (Exception exception) {

            logger.error("WhatsApp signature validation failed: {}",
                    exception.getClass().getSimpleName());

            return false;
        }
    }
}
