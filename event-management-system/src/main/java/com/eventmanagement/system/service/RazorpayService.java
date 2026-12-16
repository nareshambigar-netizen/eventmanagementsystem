
package com.eventmanagement.system.service;

import com.razorpay.Order;
import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;

import org.json.JSONObject;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

@Service
public class RazorpayService {

    @Value("${razorpay.key.id}")
    private String keyId;

    @Value("${razorpay.key.secret}")
    private String keySecret;

    @Value("${razorpay.webhook.secret:}")
    private String webhookSecret;

    /**
     * Creates a Razorpay client.
     */
    private RazorpayClient getClient() throws RazorpayException {

        if (keyId == null || keyId.isBlank()
                || keySecret == null || keySecret.isBlank()) {

            throw new IllegalStateException(
                    "Razorpay Key ID or Key Secret is missing."
            );
        }

        return new RazorpayClient(keyId, keySecret);
    }

    /**
     * Creates a Razorpay order.
     *
     * Amount must be in paise.
     * Example: INR 100 = 10000 paise.
     */
    public Order createOrder(
            long amountInPaise,
            String receipt,
            String eventName
    ) throws RazorpayException {

        if (amountInPaise < 100) {
            throw new IllegalArgumentException(
                    "Razorpay order amount must be at least INR 1.00."
            );
        }

        if (receipt == null || receipt.isBlank()) {
            throw new IllegalArgumentException(
                    "Order receipt cannot be empty."
            );
        }

        JSONObject orderRequest = new JSONObject();

        orderRequest.put("amount", amountInPaise);
        orderRequest.put("currency", "INR");
        orderRequest.put("receipt", receipt);

        JSONObject notes = new JSONObject();

        notes.put(
                "event_name",
                eventName == null ? "" : eventName
        );

        orderRequest.put("notes", notes);

        return getClient().orders.create(orderRequest);
    }

    /**
     * Verifies Razorpay Checkout payment signature.
     */
    public boolean verifyPaymentSignature(
            String orderId,
            String paymentId,
            String signature
    ) throws RazorpayException {

        if (orderId == null || orderId.isBlank()
                || paymentId == null || paymentId.isBlank()
                || signature == null || signature.isBlank()) {

            return false;
        }

        JSONObject attributes = new JSONObject();

        attributes.put("razorpay_order_id", orderId);
        attributes.put("razorpay_payment_id", paymentId);
        attributes.put("razorpay_signature", signature);

        return Utils.verifyPaymentSignature(
                attributes,
                keySecret
        );
    }

    public com.razorpay.Refund refundCapturedPayment(String paymentId, long amountInPaise) throws RazorpayException {
        if (paymentId == null || paymentId.isBlank()) {
            throw new IllegalArgumentException("A captured Razorpay payment id is required");
        }
        JSONObject request = new JSONObject();
        request.put("amount", amountInPaise);
        return getClient().payments.refund(paymentId, request);
    }

    public com.razorpay.Refund fetchRefund(String paymentId, String refundId) throws RazorpayException {
        return getClient().payments.fetchRefund(paymentId, refundId);
    }

    /**
     * Checks whether Razorpay has captured the expected payment.
     *
     * Verifies:
     * 1. Payment status is captured.
     * 2. Currency is INR.
     * 3. Order ID matches.
     * 4. Amount matches.
     */
    public boolean isPaymentCaptured(
            String paymentId,
            String expectedOrderId,
            long expectedAmount
    ) throws RazorpayException {

        if (paymentId == null || paymentId.isBlank()
                || expectedOrderId == null || expectedOrderId.isBlank()
                || expectedAmount <= 0) {

            return false;
        }

        Payment payment = getClient().payments.fetch(paymentId);

        String actualOrderId = payment.get("order_id").toString();
        String status = payment.get("status").toString();
        String currency = payment.get("currency").toString();

        Object amountObject = payment.get("amount");

        long actualAmount = ((Number) amountObject).longValue();

        return "captured".equalsIgnoreCase(status)
                && "INR".equalsIgnoreCase(currency)
                && expectedOrderId.equals(actualOrderId)
                && expectedAmount == actualAmount;
    }

    /** Fetches payments for an order and returns its captured payment, if any. */
    public Payment fetchCapturedPaymentForOrder(String orderId)
            throws RazorpayException {
        if (orderId == null || orderId.isBlank()) {
            return null;
        }

        List<Payment> payments = getClient().orders.fetchPayments(orderId);
        if (payments == null) {
            return null;
        }

        for (Payment payment : payments) {
            String status = String.valueOf(payment.get("status"));
            if ("captured".equalsIgnoreCase(status)
                    && orderId.equals(String.valueOf(payment.get("order_id")))) {
                return payment;
            }
        }
        for (Payment payment : payments) {
            String status = String.valueOf(payment.get("status"));
            if ("authorized".equalsIgnoreCase(status)
                    && orderId.equals(String.valueOf(payment.get("order_id")))) {
                JSONObject captureReq = new JSONObject();
                captureReq.put("amount", ((Number) payment.get("amount")).longValue());
                captureReq.put("currency", String.valueOf(payment.get("currency")));
                return getClient().payments.capture(String.valueOf(payment.get("id")), captureReq);
            }
        }
        return null;
    }

    /**
     * Returns the public Razorpay Key ID.
     * This value is safe to send to the frontend.
     */
    public String getKeyId() {
        return keyId;
    }

    /**
     * Verifies Razorpay webhook signature using HMAC SHA256.
     *
     * IMPORTANT:
     * rawPayload must be the original, unmodified request body.
     */
    public boolean verifyWebhookSignature(
            byte[] rawPayload,
            String signature
    ) {

        if (webhookSecret == null || webhookSecret.isBlank()
                || rawPayload == null || rawPayload.length == 0
                || signature == null
                || signature.isBlank()) {

            return false;
        }

        try {

            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec secretKey = new SecretKeySpec(
                    webhookSecret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );

            mac.init(secretKey);

            byte[] expectedSignature = mac.doFinal(rawPayload);

            byte[] receivedSignature = HexFormat.of().parseHex(
                    signature.trim()
            );

            return MessageDigest.isEqual(
                    expectedSignature,
                    receivedSignature
            );

        } catch (Exception ex) {

            return false;
        }
    }
}
