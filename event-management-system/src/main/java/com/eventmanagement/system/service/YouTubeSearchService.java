package com.eventmanagement.system.service;

import com.eventmanagement.system.dto.YouTubeVideoResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class YouTubeSearchService {
    private final String apiKey;
    private final ObjectMapper mapper;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private LocalDate quotaDay = LocalDate.now(ZoneOffset.UTC);
    private int providerSearchesToday;

    public YouTubeSearchService(@Value("${youtube.api-key:}") String apiKey, ObjectMapper mapper) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.mapper = mapper;
    }

    public boolean isConfigured() { return !apiKey.isBlank(); }

    public synchronized List<YouTubeVideoResponse> search(String query) {
        if (query == null || query.trim().length() < 3 || query.trim().length() > 100) throw new IllegalArgumentException("Search text must contain 3 to 100 characters");
        if (!isConfigured()) throw new IllegalStateException("YouTube search is not configured");
        String normalized = query.trim().replaceAll("\\s+", " ");
        String key = normalized.toLowerCase(Locale.ROOT);
        CacheEntry entry = cache.get(key);
        if (entry != null && entry.expiry.isAfter(Instant.now())) return entry.videos;
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        if (!today.equals(quotaDay)) { quotaDay = today; providerSearchesToday = 0; }
        if (providerSearchesToday >= 70) throw new IllegalStateException("Daily YouTube search limit reached; try again tomorrow");
        try {
            String scopedQuery = normalized + " education event management campus workshop";
            String url = "https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&videoCategoryId=27&safeSearch=strict&maxResults=6&q="
                    + URLEncoder.encode(scopedQuery, StandardCharsets.UTF_8) + "&key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
            providerSearchesToday++;
            HttpResponse<String> response = client.send(java.net.http.HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IllegalStateException("YouTube search is temporarily unavailable");
            List<YouTubeVideoResponse> videos = parseResults(response.body());
            if (cache.size() > 100) cache.clear();
            cache.put(key, new CacheEntry(videos, Instant.now().plus(Duration.ofMinutes(20))));
            return videos;
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("YouTube search is temporarily unavailable");
        }
    }

    List<YouTubeVideoResponse> parseResults(String json) throws Exception {
        JsonNode items = mapper.readTree(json).path("items");
        List<YouTubeVideoResponse> result = new ArrayList<>();
        for (JsonNode item : items) {
            String videoId = item.path("id").path("videoId").asString("");
            String title = item.path("snippet").path("title").asString("");
            if (videoId.isBlank() || title.isBlank() || !videoId.matches("[A-Za-z0-9_-]{6,32}")) continue;
            JsonNode thumbnails = item.path("snippet").path("thumbnails");
            String thumbnail = thumbnails.path("medium").path("url").asString(thumbnails.path("default").path("url").asString(""));
            result.add(new YouTubeVideoResponse(videoId, title, item.path("snippet").path("description").asString(""),
                    item.path("snippet").path("channelTitle").asString(""), thumbnail));
            if (result.size() == 5) break;
        }
        return List.copyOf(result);
    }

    private record CacheEntry(List<YouTubeVideoResponse> videos, Instant expiry) {}
}
