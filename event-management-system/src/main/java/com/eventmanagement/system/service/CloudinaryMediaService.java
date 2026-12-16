package com.eventmanagement.system.service;

import com.eventmanagement.system.dto.MediaAssetResponse;
import com.eventmanagement.system.entity.MediaAsset;
import com.eventmanagement.system.repository.MediaAssetRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class CloudinaryMediaService {
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 100L * 1024 * 1024;
    private static final String FOLDER = "eventsphere";

    private final MediaAssetRepository assets;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;

    public CloudinaryMediaService(MediaAssetRepository assets,
                                  String cloudName,
                                  String apiKey,
                                  String apiSecret) {
        this(assets, cloudName, apiKey, apiSecret, "");
    }

    @Autowired
    public CloudinaryMediaService(MediaAssetRepository assets,
                                  @Value("${cloudinary.cloud-name:}") String cloudName,
                                  @Value("${cloudinary.api-key:}") String apiKey,
                                  @Value("${cloudinary.api-secret:}") String apiSecret,
                                  @Value("${cloudinary.url:}") String cloudinaryUrl) {
        this.assets = assets;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.objectMapper = new ObjectMapper();
        this.cloudName = resolveCloudName(cloudName, cloudinaryUrl);
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.apiSecret = apiSecret == null ? "" : apiSecret.trim();
    }

    private static String resolveCloudName(String cloudName, String cloudinaryUrl) {
        if (cloudName != null && !cloudName.isBlank()) {
            return cloudName.trim();
        }
        if (cloudinaryUrl != null && cloudinaryUrl.contains("@")) {
            String tail = cloudinaryUrl.substring(cloudinaryUrl.lastIndexOf('@') + 1).trim();
            if (!tail.isBlank() && !tail.contains("<")) {
                return tail;
            }
        }
        return "";
    }

    public MediaAssetResponse upload(MultipartFile file, String ownerEmail) {
        if (file == null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image or video to upload.");
        String resourceType = detectAndValidate(file);
        if (!isConfigured()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cloudinary upload is not configured.");

        final byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the uploaded file.");
        }

        long timestamp = System.currentTimeMillis() / 1000;
        String signature = signature(Map.of("folder", FOLDER, "timestamp", Long.toString(timestamp)), apiSecret);
        String boundary = "----EventSphereBoundary" + UUID.randomUUID().toString().replace("-", "");
        byte[] multipartPayload = buildMultipartPayload(
                boundary,
                safeFilename(file.getOriginalFilename()),
                file.getContentType(),
                content,
                Map.of(
                        "api_key", apiKey,
                        "timestamp", Long.toString(timestamp),
                        "folder", FOLDER,
                        "signature", signature
                )
        );

        final Map<String, Object> response;
        try {
            String url = "https://api.cloudinary.com/v1_1/"
                    + URLEncoder.encode(cloudName, StandardCharsets.UTF_8) + "/"
                    + URLEncoder.encode(resourceType, StandardCharsets.UTF_8) + "/upload";
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofMinutes(3))
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(multipartPayload))
                    .build();
            HttpResponse<String> httpResponse = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (httpResponse.statusCode() < 200 || httpResponse.statusCode() >= 300) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cloudinary rejected the upload (HTTP " + httpResponse.statusCode() + ").");
            }
            response = objectMapper.readValue(httpResponse.body(), new TypeReference<>() {});
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cloudinary upload could not be completed.");
        }

        if (response == null || !(response.get("secure_url") instanceof String secureUrl)
                || !(response.get("public_id") instanceof String publicId)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cloudinary returned an incomplete upload response.");
        }

        MediaAsset asset = new MediaAsset();
        asset.setAssetId(stringValue(response.get("asset_id"), publicId));
        asset.setPublicId(publicId);
        asset.setSecureUrl(secureUrl);
        asset.setResourceType(resourceType);
        asset.setFormat(stringValue(response.get("format"), "unknown"));
        asset.setBytes(numberValue(response.get("bytes"), content.length));
        asset.setOwnerEmail(ownerEmail.trim().toLowerCase());
        return MediaAssetResponse.from(assets.save(asset));
    }

    private static byte[] buildMultipartPayload(
            String boundary,
            String filename,
            String contentType,
            byte[] fileBytes,
            Map<String, String> fields) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (Map.Entry<String, String> entry : fields.entrySet()) {
                out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                out.write(("Content-Disposition: form-data; name=\"" + entry.getKey() + "\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                out.write("\r\n".getBytes(StandardCharsets.UTF_8));
            }
            out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(("Content-Type: " + (contentType != null ? contentType : "application/octet-stream") + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(fileBytes);
            out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not build multipart upload payload", ex);
        }
    }

    public boolean isConfigured() {
        return present(cloudName) && present(apiKey) && present(apiSecret);
    }

    static String signature(Map<String, String> parameters, String secret) {
        try {
            String canonical = new TreeMap<>(parameters).entrySet().stream()
                    .map(entry -> entry.getKey() + "=" + entry.getValue())
                    .collect(java.util.stream.Collectors.joining("&"));
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(digest.digest((canonical + secret).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not sign Cloudinary request", ex);
        }
    }

    private String detectAndValidate(MultipartFile file) {
        String contentType = file.getContentType();
        boolean image = isSupportedImage(contentType);
        boolean video = isSupportedVideo(contentType);
        if (!image && !video) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a valid JPEG, PNG, GIF, WebP, MP4, WebM, or MOV file.");
        long limit = image ? MAX_IMAGE_BYTES : MAX_VIDEO_BYTES;
        if (file.getSize() > limit) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, image ? "Images must be 10 MB or smaller." : "Videos must be 100 MB or smaller.");
        byte[] header;
        try (var input = file.getInputStream()) { header = input.readNBytes(12); }
        catch (IOException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the uploaded file."); }
        if (image && !matchesImageSignature(contentType, header) || video && !matchesVideoSignature(contentType, header)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The file contents do not match the selected image or video type.");
        }
        return image ? "image" : "video";
    }

    private boolean isSupportedImage(String type) {
        return type != null && switch (type.toLowerCase()) {
            case "image/jpeg", "image/png", "image/gif", "image/webp" -> true;
            default -> false;
        };
    }

    private boolean isSupportedVideo(String type) {
        return type != null && switch (type.toLowerCase()) {
            case "video/mp4", "video/webm", "video/quicktime" -> true;
            default -> false;
        };
    }

    private boolean matchesImageSignature(String type, byte[] bytes) {
        if (bytes.length < 4) return false;
        return switch (type.toLowerCase()) {
            case "image/jpeg" -> (bytes[0] & 255) == 0xff && (bytes[1] & 255) == 0xd8 && (bytes[2] & 255) == 0xff;
            case "image/png" -> bytes.length >= 8 && (bytes[0] & 255) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4e && bytes[3] == 0x47
                    && bytes[4] == 0x0d && bytes[5] == 0x0a && bytes[6] == 0x1a && bytes[7] == 0x0a;
            case "image/gif" -> bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == '8';
            case "image/webp" -> bytes.length >= 12 && ascii(bytes, 0, 4).equals("RIFF") && ascii(bytes, 8, 4).equals("WEBP");
            default -> false;
        };
    }

    private boolean matchesVideoSignature(String type, byte[] bytes) {
        if (type == null || bytes.length < 12) return false;
        return switch (type.toLowerCase()) {
            case "video/mp4", "video/quicktime" -> ascii(bytes, 4, 4).equals("ftyp");
            case "video/webm" -> (bytes[0] & 255) == 0x1a && (bytes[1] & 255) == 0x45 && (bytes[2] & 255) == 0xdf && (bytes[3] & 255) == 0xa3;
            default -> false;
        };
    }

    private String ascii(byte[] bytes, int offset, int length) { return new String(bytes, offset, length, StandardCharsets.US_ASCII); }
    private String safeFilename(String name) { return name == null ? "upload" : name.replaceAll("[^A-Za-z0-9._-]", "_"); }
    private String stringValue(Object value, String fallback) { return value instanceof String text && !text.isBlank() ? text : fallback; }
    private long numberValue(Object value, long fallback) { return value instanceof Number number ? number.longValue() : fallback; }
    private boolean present(String value) { return value != null && !value.isBlank(); }
}
