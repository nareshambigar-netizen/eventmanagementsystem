package com.eventmanagement.system.repository;

import com.eventmanagement.system.entity.FirebaseDevice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface FirebaseDeviceRepository extends JpaRepository<FirebaseDevice, Long> {
    Optional<FirebaseDevice> findByRegistrationToken(String registrationToken);
    List<FirebaseDevice> findByUser_UserId(Long userId);
    void deleteByRegistrationTokenAndUser_UserId(String registrationToken, Long userId);
    void deleteByRegistrationToken(String registrationToken);
}
