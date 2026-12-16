package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.FirebaseDevice;
import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.repository.FirebaseDeviceRepository;
import com.eventmanagement.system.repository.UserRepository;
import com.google.firebase.messaging.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;

@Service
public class FirebasePushService {
    private final FirebaseDeviceRepository devices;
    private final UserRepository users;
    private final FirebaseMessaging messaging;

    public FirebasePushService(FirebaseDeviceRepository devices, UserRepository users,
                               ObjectProvider<FirebaseMessaging> messagingProvider) {
        this.devices = devices;
        this.users = users;
        this.messaging = messagingProvider.getIfAvailable();
    }

    public boolean isConfigured() { return messaging != null; }

    @Transactional
    public void registerDevice(String email, String token) {
        if (!isConfigured()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Push notifications are not configured on this server.");
        if (token == null || token.isBlank() || token.length() > 4096)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid device token is required.");
        User user = users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
        FirebaseDevice device = devices.findByRegistrationToken(token).orElseGet(FirebaseDevice::new);
        if (device.getId() != null && !device.getUser().getUserId().equals(user.getUserId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This device is already linked to another account.");
        }
        device.setUser(user);
        device.setRegistrationToken(token);
        devices.save(device);
    }

    @Transactional
    public void unregisterDevice(String email, String token) {
        User user = users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
        devices.deleteByRegistrationTokenAndUser_UserId(token, user.getUserId());
    }

    public void sendToUser(Long userId, String title, String body, Map<String, String> data) {
        if (!isConfigured()) return;
        List<FirebaseDevice> userDevices = devices.findByUser_UserId(userId);
        for (int start = 0; start < userDevices.size(); start += 500) {
            List<FirebaseDevice> batch = userDevices.subList(start, Math.min(start + 500, userDevices.size()));
            MulticastMessage message = MulticastMessage.builder()
                    .addAllTokens(batch.stream().map(FirebaseDevice::getRegistrationToken).toList())
                    .setNotification(Notification.builder().setTitle(title).setBody(body).build())
                    .putAllData(data)
                    .build();
            try {
                BatchResponse response = messaging.sendEachForMulticast(message);
                for (int i = 0; i < response.getResponses().size(); i++) {
                    SendResponse result = response.getResponses().get(i);
                    if (!result.isSuccessful() && result.getException() instanceof FirebaseMessagingException ex
                            && ex.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED) {
                        devices.deleteByRegistrationToken(batch.get(i).getRegistrationToken());
                    }
                }
            } catch (FirebaseMessagingException ignored) {
                // Push is best-effort; persisted in-app/email notifications remain available.
            }
        }
    }
}
