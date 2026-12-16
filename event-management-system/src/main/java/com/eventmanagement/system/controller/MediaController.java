package com.eventmanagement.system.controller;

import com.eventmanagement.system.dto.MediaAssetResponse;
import com.eventmanagement.system.service.CloudinaryMediaService;
import com.eventmanagement.system.service.MediaCacheService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

@RestController
@RequestMapping("/api/media")
public class MediaController {
    private final CloudinaryMediaService mediaService;
    private final MediaCacheService mediaCacheService;

    public MediaController(CloudinaryMediaService mediaService, MediaCacheService mediaCacheService) {
        this.mediaService = mediaService;
        this.mediaCacheService = mediaCacheService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MediaAssetResponse upload(@RequestPart("file") MultipartFile file, Authentication authentication) {
        return mediaService.upload(file, authentication.getName());
    }

    @GetMapping("/image")
    public ResponseEntity<byte[]> getCachedImage(@RequestParam("url") String url) {
        MediaCacheService.CachedImage image = mediaCacheService.getOrFetch(url);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .header(HttpHeaders.CACHE_CONTROL, CacheControl.maxAge(Duration.ofHours(1)).cachePublic().getHeaderValue())
                .body(image.bytes());
    }
}
