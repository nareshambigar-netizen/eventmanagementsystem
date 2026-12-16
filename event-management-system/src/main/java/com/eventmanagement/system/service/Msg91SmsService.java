package com.eventmanagement.system.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class Msg91SmsService {
    private final RestClient client;
    private final String authKey;
    private final String otpTemplateId;
    private final String smsTemplateId;

    public Msg91SmsService(@Value("${msg91.auth-key:}") String authKey,
                           @Value("${msg91.otp-template-id:}") String otpTemplateId,
                           @Value("${msg91.sms-template-id:}") String smsTemplateId) {
        this.authKey = authKey == null ? "" : authKey.trim();
        this.otpTemplateId = otpTemplateId == null ? "" : otpTemplateId.trim();
        this.smsTemplateId = smsTemplateId == null ? "" : smsTemplateId.trim();
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(6));
        requests.setReadTimeout(Duration.ofSeconds(15));
        this.client = RestClient.builder().requestFactory(requests).build();
    }

    public boolean isOtpConfigured() { return !authKey.isBlank() && !otpTemplateId.isBlank(); }
    public boolean isSmsConfigured() { return !authKey.isBlank() && !smsTemplateId.isBlank(); }

    public void sendOtp(String mobile) {
        requireOtpConfiguration();
        String number = normalizeIndianMobile(mobile);
        String url = UriComponentsBuilder.fromUriString("https://control.msg91.com/api/v5/otp")
                .queryParam("template_id", otpTemplateId).queryParam("mobile", number)
                .queryParam("otp_length", 6).queryParam("otp_expiry", 10)
                .queryParam("realTimeResponse", 1).build().encode().toUriString();
        Map<?, ?> result = post(url, Map.of());
        if (!"success".equalsIgnoreCase(String.valueOf(result.get("type")))) failProviderCall();
    }

    public boolean verifyOtp(String mobile, String code) {
        requireOtpConfiguration();
        if (code == null || !code.matches("^[0-9]{4,9}$")) return false;
        String number = normalizeIndianMobile(mobile);
        String url = UriComponentsBuilder.fromUriString("https://control.msg91.com/api/v5/otp/verify")
                .queryParam("otp", code).queryParam("mobile", number).build().encode().toUriString();
        try {
            Map<?, ?> result = client.get().uri(url).header("authkey", authKey)
                    .accept(MediaType.APPLICATION_JSON).retrieve().body(Map.class);
            return result != null && "success".equalsIgnoreCase(String.valueOf(result.get("type")));
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 401) throw providerUnavailable();
            if (ex.getStatusCode().is4xxClientError()) return false;
            throw providerUnavailable();
        } catch (RuntimeException ex) {
            throw providerUnavailable();
        }
    }

    public void sendNotification(String mobile, String message) {
        if (!isSmsConfigured() || mobile == null || mobile.isBlank()) return;
        String number = normalizeIndianMobile(mobile);
        String safeMessage = message == null ? "There is a new update in your EventSphere account." : message;
        Map<String, Object> recipient = Map.of("mobiles", number, "VAR1", safeMessage.substring(0, Math.min(500, safeMessage.length())));
        Map<String, Object> payload = Map.of("template_id", smsTemplateId, "realTimeResponse", "1", "recipients", List.of(recipient));
        Map<?, ?> result = post("https://control.msg91.com/api/v5/flow", payload);
        if (result != null && result.containsKey("type") && !"success".equalsIgnoreCase(String.valueOf(result.get("type")))) {
            throw providerUnavailable();
        }
    }

    public static String normalizeIndianMobile(String mobile) {
        if (mobile == null || !mobile.matches("^[6-9][0-9]{9}$"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid 10-digit Indian mobile number.");
        return "91" + mobile;
    }

    private Map<?, ?> post(String url, Map<String, ?> body) {
        try {
            Map<?, ?> result = client.post().uri(url).header("authkey", authKey)
                    .contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                    .body(body).retrieve().body(Map.class);
            if (result == null) throw providerUnavailable();
            return result;
        } catch (RestClientResponseException ex) {
            throw providerUnavailable();
        } catch (RuntimeException ex) {
            if (ex instanceof ResponseStatusException status) throw status;
            throw providerUnavailable();
        }
    }

    private void requireOtpConfiguration() {
        if (!isOtpConfigured()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SMS verification is not configured.");
    }

    private ResponseStatusException providerUnavailable() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The SMS provider could not complete the request. Try again shortly.");
    }

    private void failProviderCall() { throw providerUnavailable(); }
}
