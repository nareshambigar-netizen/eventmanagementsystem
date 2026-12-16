package com.eventmanagement.system.service;

import com.eventmanagement.system.dto.YouTubeVideoResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class YouTubeSearchServiceTests {
    private final YouTubeSearchService service = new YouTubeSearchService("test-key", new ObjectMapper());

    @Test
    void parsesOnlyValidYouTubeVideoRecords() throws Exception {
        String json = "{\"items\":["
                + "{\"id\":{\"videoId\":\"abcDEF_123\"},\"snippet\":{\"title\":\"Campus fest\",\"description\":\"Show reel\",\"channelTitle\":\"College TV\",\"thumbnails\":{\"medium\":{\"url\":\"https://img.example/thumb.jpg\"}}}},"
                + "{\"id\":{\"videoId\":\"bad id\"},\"snippet\":{\"title\":\"Ignore invalid ID\"}}]}";
        List<YouTubeVideoResponse> results = service.parseResults(json);
        assertEquals(1, results.size());
        assertEquals("abcDEF_123", results.getFirst().videoId());
        assertEquals("Campus fest", results.getFirst().title());
        assertEquals("https://img.example/thumb.jpg", results.getFirst().thumbnailUrl());
    }

    @Test
    void rejectsShortOrLongQueriesBeforeCallingProvider() {
        assertThrows(IllegalArgumentException.class, () -> service.search("hi"));
        assertThrows(IllegalArgumentException.class, () -> service.search("x".repeat(101)));
    }

    @Test
    void missingApiKeyNeverCallsProvider() {
        YouTubeSearchService unconfigured = new YouTubeSearchService("", new ObjectMapper());
        assertFalse(unconfigured.isConfigured());
        assertThrows(IllegalStateException.class, () -> unconfigured.search("campus event"));
    }
}
