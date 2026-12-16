package com.eventmanagement.system.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class RazorpaySignatureTests {
    private static final String PAYMENT_SECRET = "unit-test-payment-secret";
    private static final String WEBHOOK_SECRET = "unit-test-webhook-secret";
    private final RazorpayService razorpay = new RazorpayService();

    @BeforeEach
    void configureTestOnlySecrets() throws Exception {
        setField("keySecret", PAYMENT_SECRET);
        setField("webhookSecret", WEBHOOK_SECRET);
    }

    @Test
    void verifiesCheckoutSignatureAndRejectsTampering() throws Exception {
        String expected = hmac(PAYMENT_SECRET, "order_test_1|pay_test_1");
        assertTrue(razorpay.verifyPaymentSignature("order_test_1", "pay_test_1", expected));
        assertFalse(razorpay.verifyPaymentSignature("order_test_1", "pay_test_2", expected));
        assertFalse(razorpay.verifyPaymentSignature("", "pay_test_1", expected));
    }

    @Test
    void verifiesWebhookAgainstExactRawPayload() throws Exception {
        byte[] payload = "{\"event\":\"payment.captured\"}".getBytes(StandardCharsets.UTF_8);
        String signature = hmac(WEBHOOK_SECRET, payload);
        assertTrue(razorpay.verifyWebhookSignature(payload, signature));
        assertFalse(razorpay.verifyWebhookSignature("{\"event\":\"payment.failed\"}".getBytes(StandardCharsets.UTF_8), signature));
        assertFalse(razorpay.verifyWebhookSignature(payload, "not-hex"));
        assertFalse(razorpay.verifyWebhookSignature(payload, ""));
    }

    private void setField(String name, String value) throws Exception {
        Field field = RazorpayService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(razorpay, value);
    }

    private static String hmac(String secret, String content) throws Exception {
        return hmac(secret, content.getBytes(StandardCharsets.UTF_8));
    }

    private static String hmac(String secret, byte[] content) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(content));
    }
}
