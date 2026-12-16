package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.MobileOtpRequest;
import com.eventmanagement.system.security.JwtService;
import com.eventmanagement.system.service.AuthRateLimitService;
import com.eventmanagement.system.service.Msg91SmsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/otp/mobile")
public class MobileOtpController {
    private final Msg91SmsService sms;
    private final JwtService jwt;
    private final AuthRateLimitService rateLimits;

    public MobileOtpController(Msg91SmsService sms, JwtService jwt, AuthRateLimitService rateLimits) {
        this.sms = sms;
        this.jwt = jwt;
        this.rateLimits = rateLimits;
    }

    @GetMapping("/status")
    public Map<String, Boolean> status() { return Map.of("required", sms.isOtpConfigured()); }

    @PostMapping("/send")
    public ResponseEntity<Map<String, String>> send(@Valid @RequestBody MobileOtpRequest request,
                                                      HttpServletRequest servletRequest) {
        rateLimits.assertAllowed("msg91-otp-send", request.mobile(), servletRequest.getRemoteAddr(), 4, Duration.ofMinutes(15));
        sms.sendOtp(request.mobile());
        return ResponseEntity.accepted().body(Map.of("message", "The verification code was sent to your mobile."));
    }

    @PostMapping("/verify")
    public Map<String, Object> verify(@Valid @RequestBody MobileOtpRequest request,
                                      HttpServletRequest servletRequest) {
        rateLimits.assertAllowed("msg91-otp-verify", request.mobile(), servletRequest.getRemoteAddr(), 8, Duration.ofMinutes(15));
        if (!sms.verifyOtp(request.mobile(), request.code())) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,
                    "That code is incorrect or expired. Request a new code and try again.");
        }
        return Map.of("verified", true, "mobileVerificationToken", jwt.generateMobileVerificationToken(request.mobile()));
    }
}
