package com.eventmanagement.system.dto;

import com.eventmanagement.system.entity.MediaAsset;
import java.time.LocalDateTime;

public record MediaAssetResponse(Long id, String assetId, String publicId, String secureUrl,
                                 String resourceType, String format, long bytes, LocalDateTime createdAt) {
    public static MediaAssetResponse from(MediaAsset asset) {
        return new MediaAssetResponse(asset.getId(), asset.getAssetId(), asset.getPublicId(),
                asset.getSecureUrl(), asset.getResourceType(), asset.getFormat(), asset.getBytes(), asset.getCreatedAt());
    }
}
