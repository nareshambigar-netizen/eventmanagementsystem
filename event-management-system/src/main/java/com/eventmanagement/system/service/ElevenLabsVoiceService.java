package com.eventmanagement.system.service;

import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@Service
public class ElevenLabsVoiceService {
    private final String apiKey;
    private final String voiceId;
    private final ObjectMapper objectMapper;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ElevenLabsVoiceService(@Value("${elevenlabs.api-key:}") String apiKey,
                                  @Value("${elevenlabs.voice-id:}") String voiceId,
                                  ObjectMapper objectMapper) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.voiceId = voiceId == null ? "" : voiceId.trim();
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && voiceId.matches("[A-Za-z0-9_-]{4,128}");
    }

    public byte[] synthesize(String text) {
        if (!isConfigured()) throw new IllegalStateException("ElevenLabs voice output is not configured");
        if (text == null || text.isBlank() || text.length() > 800) throw new IllegalArgumentException("Voice text must contain 1 to 800 characters");
        try {
            String body = objectMapper.writeValueAsString(Map.of("text", text.trim(), "model_id", "eleven_multilingual_v2"));
            URI uri = URI.create("https://api.elevenlabs.io/v1/text-to-speech/" + voiceId + "?output_format=mp3_44100_128");
            java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(25)).header("xi-api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300 || response.body() == null || response.body().length == 0) {
                throw new IllegalStateException("ElevenLabs could not generate speech");
            }
            return response.body();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("ElevenLabs voice output is temporarily unavailable");
        }
    }
}
