package com.eventmanagement.system.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class CloudinaryMediaServiceTests {
    @Test
    void signsSortedCloudinaryParametersWithSha1() {
        assertEquals("1dfca789ef6b45a2031f00dd65e590bd93774366",
                CloudinaryMediaService.signature(Map.of("timestamp", "1700000000", "folder", "eventsphere"), "secret"));
    }

    @Test
    void rejectsContentThatIsNotAnAllowedImageOrVideo() {
        CloudinaryMediaService service = new CloudinaryMediaService(null, "", "", "");
        MockMultipartFile file = new MockMultipartFile("file", "note.txt", "text/plain", "not media".getBytes());
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> service.upload(file, "user@example.com"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void doesNotPretendToUploadWhenCloudinaryIsNotConfigured() {
        CloudinaryMediaService service = new CloudinaryMediaService(null, "", "", "");
        byte[] pngHeader = new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", pngHeader);
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> service.upload(file, "user@example.com"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }
}
