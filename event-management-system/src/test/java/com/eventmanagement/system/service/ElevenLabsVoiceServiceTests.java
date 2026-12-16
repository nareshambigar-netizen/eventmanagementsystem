package com.eventmanagement.system.service;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ElevenLabsVoiceServiceTests {
    @Test
    void missingProviderConfigurationFailsWithoutNetworkRequests() {
        ElevenLabsVoiceService service = new ElevenLabsVoiceService("", "", new ObjectMapper());
        assertFalse(service.isConfigured());
        assertThrows(IllegalStateException.class, () -> service.synthesize("Hello"));
    }

    @Test
    void voiceTextIsBoundedBeforeAnyProviderRequest() {
        ElevenLabsVoiceService service = new ElevenLabsVoiceService("test-key", "voice_test_123", new ObjectMapper());
        assertTrue(service.isConfigured());
        assertThrows(IllegalArgumentException.class, () -> service.synthesize("x".repeat(801)));
        assertThrows(IllegalArgumentException.class, () -> service.synthesize(" "));
    }

    @Test
    void invalidVoiceIdCannotBeUsedToBuildAnExternalUrl() {
        ElevenLabsVoiceService service = new ElevenLabsVoiceService("test-key", "../other-endpoint", new ObjectMapper());
        assertFalse(service.isConfigured());
        assertThrows(IllegalStateException.class, () -> service.synthesize("Hello"));
    }
}
