package com.eventmanagement.system.service;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Bounded, SSRF-safe image cache and background prefetcher for upcoming event/post media. */
@Service
public class MediaCacheService {

    private static final int MAX_CACHE_ENTRIES = 120;
    private static final int MAX_IMAGE_BYTES = 8 * 1024 * 1024;
    private static final Duration CACHE_TTL = Duration.ofMinutes(30);

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(6))
            .build();
    private final ExecutorService executor = Executors.newFixedThreadPool(4, runnable -> {
        Thread t = new Thread(runnable, "eventsphere-media-prefetch");
        t.setDaemon(true);
        return t;
    });
    private final Map<String, CachedImage> cache = new ConcurrentHashMap<>();

    public void prefetchUrls(Collection<String> urls) {
        if (urls == null || urls.isEmpty()) return;
        for (String raw : urls) {
            if (raw == null || raw.isBlank()) continue;
            String url = raw.trim();
            if (!isSafePublicImageUrl(url)) continue;
            CachedImage existing = cache.get(url);
            if (existing != null && existing.expiresAt().isAfter(Instant.now())) continue;
            executor.submit(() -> {
                try {
                    fetchAndCache(url);
                } catch (Exception ignored) {
                    // Best-effort prefetch
                }
            });
        }
    }

    public CachedImage getOrFetch(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("Image URL is required");
        }
        String url = rawUrl.trim();
        if (!isSafePublicImageUrl(url)) {
            throw new IllegalArgumentException("Unsupported or unsafe image URL");
        }
        CachedImage existing = cache.get(url);
        if (existing != null && existing.expiresAt().isAfter(Instant.now())) {
            return existing;
        }
        return fetchAndCache(url);
    }

    private CachedImage fetchAndCache(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Upstream image returned HTTP " + response.statusCode());
            }
            byte[] bytes = response.body();
            if (bytes == null || bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
                throw new IllegalStateException("Image size is empty or exceeds limit");
            }
            String contentType = response.headers().firstValue("Content-Type").orElse("image/jpeg");
            if (!contentType.toLowerCase().startsWith("image/")) {
                throw new IllegalStateException("Upstream resource is not an image");
            }
            MediaType.parseMediaType(contentType);
            CachedImage item = new CachedImage(bytes, contentType, Instant.now().plus(CACHE_TTL));
            if (cache.size() >= MAX_CACHE_ENTRIES) {
                cache.clear();
            }
            cache.put(url, item);
            return item;
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Could not download image", ex);
        }
    }

    static boolean isSafePublicImageUrl(String url) {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) return false;
            if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) return false;
            String lowerHost = host.toLowerCase();
            if ("localhost".equals(lowerHost) || lowerHost.endsWith(".local")) return false;
            InetAddress addr = InetAddress.getByName(host);
            return !addr.isAnyLocalAddress()
                    && !addr.isLoopbackAddress()
                    && !addr.isLinkLocalAddress()
                    && !addr.isSiteLocalAddress();
        } catch (Exception ex) {
            return false;
        }
    }

    public record CachedImage(byte[] bytes, String contentType, Instant expiresAt) {}
}
