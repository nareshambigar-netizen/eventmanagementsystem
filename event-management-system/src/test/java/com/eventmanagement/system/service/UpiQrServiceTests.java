package com.eventmanagement.system.service;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class UpiQrServiceTests {

    @Test
    void freeEventDoesNotNeedOrStoreUpiId() {
        assertNull(UpiIdValidator.normalizeForEventType("FREE", null));
    }

    @Test
    void paidEventRequiresValidUpiId() {
        assertEquals("events@upi", UpiIdValidator.normalizeForEventType("PAID", " events@upi "));
        assertThrows(IllegalArgumentException.class, () -> UpiIdValidator.normalizeForEventType("PAID", null));
        assertThrows(IllegalArgumentException.class, () -> UpiIdValidator.normalizeForEventType("PAID", "not-a-vpa"));
    }

    @Test
    void upiUriUsesBackendAmountAndEncodesUserSuppliedText() {
        String uri = UpiQrService.buildUpiUri(
                "campus.events@upi", "College Events & Activities", new java.math.BigDecimal("500.00"),
                "Tech Fest & Talks", 42L);

        assertTrue(uri.startsWith("upi://pay?"));
        var query = UriComponentsBuilder.fromUriString(uri).build().getQueryParams();
        assertEquals("campus.events@upi", query.getFirst("pa"));
        assertEquals("College Events & Activities", UriUtils.decode(query.getFirst("pn"), StandardCharsets.UTF_8));
        assertEquals("500.00", query.getFirst("am"));
        assertEquals("INR", query.getFirst("cu"));
        String note = UriUtils.decode(query.getFirst("tn"), StandardCharsets.UTF_8);
        assertTrue(note.contains("Tech Fest & Talks"));
        assertTrue(note.contains("42"));
    }

    @Test
    void qrOutputIsAnActualPngImage() throws Exception {
        String dataUrl = UpiQrService.toPngDataUrl("upi://pay?pa=college.events@upi&am=500.00&cu=INR");
        assertTrue(dataUrl.startsWith("data:image/png;base64,"));
        byte[] png = Base64.getDecoder().decode(dataUrl.substring("data:image/png;base64,".length()));
        var image = ImageIO.read(new ByteArrayInputStream(png));
        assertNotNull(image);
        assertEquals(360, image.getWidth());
        assertEquals(360, image.getHeight());
    }
}
