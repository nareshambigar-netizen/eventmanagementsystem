package com.eventmanagement.system.service;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class Msg91SmsServiceTests {
    @Test
    void normalizesOnlyValidIndianMobileNumbers() {
        assertEquals("919876543210", Msg91SmsService.normalizeIndianMobile("9876543210"));
        assertThrows(ResponseStatusException.class, () -> Msg91SmsService.normalizeIndianMobile("123"));
    }

    @Test
    void providerUnavailableWhenOtpIsNotConfigured() {
        Msg91SmsService service = new Msg91SmsService("", "", "");
        assertFalse(service.isOtpConfigured());
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.sendOtp("9876543210"));
        assertEquals(503, error.getStatusCode().value());
    }
}
