package com.eventmanagement.system.service;

import com.eventmanagement.system.dto.UpiQrResponse;
import com.eventmanagement.system.entity.Event;
import com.eventmanagement.system.entity.Registration;
import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.repository.RegistrationRepository;
import com.eventmanagement.system.repository.UserRepository;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import java.awt.image.BufferedImage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;

@Service
public class UpiQrService {
    private final RegistrationRepository registrationRepository;
    private final UserRepository userRepository;

    public UpiQrService(RegistrationRepository registrationRepository, UserRepository userRepository) {
        this.registrationRepository = registrationRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UpiQrResponse createForPendingRegistration(Long registrationId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));
        if (!"STUDENT".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException("Only participants can access payment QR codes");
        }
        Registration registration = registrationRepository
                .findByRegistrationIdAndUser_UserId(registrationId, user.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("Pending registration not found"));
        if (!"PAYMENT_PENDING".equalsIgnoreCase(registration.getRegistrationStatus())) {
            throw new IllegalArgumentException("A UPI QR is available only for a pending paid registration");
        }
        Event event = registration.getEvent();
        if (!"APPROVED".equalsIgnoreCase(event.getApprovalStatus())
                || !"UPCOMING".equalsIgnoreCase(event.getEventStatus())
                || !"PAID".equalsIgnoreCase(event.getEventType())) {
            throw new IllegalArgumentException("This event is not accepting paid registrations");
        }
        String vpa = event.getUpiId();
        if (!UpiIdValidator.isValid(vpa)) {
            throw new IllegalArgumentException("This paid event has no valid event-specific UPI ID configured");
        }
        BigDecimal amount = event.getRegistrationFee();
        if (amount == null || amount.compareTo(BigDecimal.ONE) < 0) {
            throw new IllegalArgumentException("This event has no valid payable amount");
        }
        String uri = buildUpiUri(vpa, event.getOrganizer().getOrganizerName(), amount, event.getEventName(), registrationId);
        return new UpiQrResponse(registrationId, event.getEventName(), event.getEventImage(), vpa,
                amount.setScale(2), "INR", uri, toPngDataUrl(uri), "PENDING",
                "This direct UPI QR is not payment-verified. Registration is confirmed only after verified Razorpay payment.");
    }

    static String buildUpiUri(String vpa, String payee, BigDecimal amount, String eventName, Long registrationId) {
        String note = "EventSphere " + eventName + " registration " + registrationId;
        return UriComponentsBuilder.fromUriString("upi://pay")
                .queryParam("pa", vpa.trim())
                .queryParam("pn", safeText(payee, "EventSphere Organizer", 50))
                .queryParam("am", amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString())
                .queryParam("cu", "INR")
                .queryParam("tn", safeText(note, "EventSphere registration", 80))
                .build().encode(StandardCharsets.UTF_8).toUriString();
    }

    private static String safeText(String value, String fallback, int maxLength) {
        String text = value == null || value.isBlank() ? fallback : value.trim();
        return text.length() > maxLength ? text.substring(0, maxLength) : text;
    }

    static String toPngDataUrl(String content) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.MARGIN, 2);
            BitMatrix matrix = new MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, 360, 360, hints);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < matrix.getHeight(); y++) {
                for (int x = 0; x < matrix.getWidth(); x++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
                }
            }
            ImageIO.write(image, "PNG", output);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (WriterException | IOException ex) {
            throw new IllegalStateException("Could not generate the UPI payment QR code", ex);
        }
    }
}
