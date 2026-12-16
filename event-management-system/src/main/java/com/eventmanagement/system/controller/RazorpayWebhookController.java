package com.eventmanagement.system.controller;

import com.eventmanagement.system.service.PaymentService;
import com.eventmanagement.system.service.RazorpayService;
import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.nio.charset.StandardCharsets;
import org.json.JSONException;

@RestController
@RequestMapping({"/api/participant/payments/webhook", "/api/webhooks/razorpay"})
public class RazorpayWebhookController {

    private final RazorpayService razorpayService;
    private final PaymentService paymentService;

    public RazorpayWebhookController(
            RazorpayService razorpayService,
            PaymentService paymentService) {
        this.razorpayService = razorpayService;
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> receiveWebhook(
            @RequestBody byte[] rawPayload,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        if (!razorpayService.verifyWebhookSignature(rawPayload, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid Razorpay webhook signature"));
        }

        JSONObject root;
        try {
            root = new JSONObject(new String(rawPayload, StandardCharsets.UTF_8));
        } catch (JSONException ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Invalid payment webhook payload"));
        }

        String event = root.optString("event");
        if (!"payment.captured".equals(event)
                && !"payment.failed".equals(event)
                && !"order.paid".equals(event)) {
            return ResponseEntity.ok(Map.of("message", "Webhook event ignored"));
        }

        try {
            JSONObject payload = root.getJSONObject("payload");
            if ("order.paid".equals(event)) {
                JSONObject order = payload.getJSONObject("order").getJSONObject("entity");
                if (!"paid".equalsIgnoreCase(order.getString("status"))) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("message", "Order webhook is not marked paid"));
                }
                paymentService.reconcilePaidOrder(order.getString("id"));
            } else {
                JSONObject payment = payload.getJSONObject("payment").getJSONObject("entity");
                if ("payment.captured".equals(event)) {
                    paymentService.recordCapturedPayment(
                            payment.getString("order_id"), payment.getString("id"),
                            payment.getLong("amount"), payment.getString("currency"),
                            payment.getString("status"));
                } else {
                    paymentService.recordFailedPayment(
                            payment.getString("order_id"), payment.getString("id"),
                            payment.getLong("amount"), payment.getString("currency"),
                            payment.getString("status"));
                }
            }
            return ResponseEntity.ok(Map.of("message", "Webhook processed"));
        } catch (JSONException ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Invalid payment webhook payload"));
        } catch (RuntimeException ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message", "Webhook processing failed; retry delivery"));
        }
    }
}
