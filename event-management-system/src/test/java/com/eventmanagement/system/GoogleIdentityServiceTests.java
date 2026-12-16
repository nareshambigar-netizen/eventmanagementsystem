package com.eventmanagement.system;

import com.eventmanagement.system.service.GoogleIdentityService;
import com.eventmanagement.system.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest
class GoogleIdentityServiceTests {
    @Autowired
    private GoogleIdentityService googleIdentityService;
    @Autowired
    private JwtService jwtService;

    @Test
    void refusesGoogleSignInWhenProviderIsNotConfigured() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> googleIdentityService.authenticateExistingAccount("credential"));
        assertEquals(503, error.getStatusCode().value());
    }

    @Test
    void mobileVerificationProofIsSignedAndBoundToTheVerifiedNumber() {
        String proof = jwtService.generateMobileVerificationToken("9876543210");
        assertTrue(jwtService.isMobileVerificationTokenValid(proof, "9876543210"));
        assertFalse(jwtService.isMobileVerificationTokenValid(proof, "9876543211"));
        assertFalse(jwtService.isMobileVerificationTokenValid("invalid", "9876543210"));
    }
}
