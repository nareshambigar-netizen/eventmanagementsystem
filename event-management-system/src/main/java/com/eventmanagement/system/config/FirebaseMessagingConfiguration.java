package com.eventmanagement.system.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Path;

@Configuration
public class FirebaseMessagingConfiguration {
    @Bean
    @org.springframework.context.annotation.Conditional(FirebaseProjectConfigured.class)
    FirebaseMessaging firebaseMessaging(
            @Value("${firebase.project-id}") String projectId,
            @Value("${firebase.credentials-path:}") String credentialsPath) throws IOException {
        GoogleCredentials credentials;
        if (credentialsPath == null || credentialsPath.isBlank()) {
            credentials = GoogleCredentials.getApplicationDefault();
        } else {
            try (FileInputStream input = new FileInputStream(Path.of(credentialsPath).toFile())) {
                credentials = GoogleCredentials.fromStream(input);
            }
        }
        FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(credentials)
                .setProjectId(projectId)
                .build();
        FirebaseApp app = FirebaseApp.getApps().stream()
                .filter(existing -> "eventsphere-messaging".equals(existing.getName()))
                .findFirst().orElseGet(() -> FirebaseApp.initializeApp(options, "eventsphere-messaging"));
        return FirebaseMessaging.getInstance(app);
    }
}

class FirebaseProjectConfigured implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        if (!Boolean.parseBoolean(context.getEnvironment().getProperty("firebase.enabled", "true"))) {
            return false;
        }
        String projectId = context.getEnvironment().getProperty("firebase.project-id");
        String credentialsPath = context.getEnvironment().getProperty("firebase.credentials-path");
        String applicationCredentials = context.getEnvironment().getProperty("GOOGLE_APPLICATION_CREDENTIALS");
        if (projectId == null || projectId.isBlank()) {
            return false;
        }
        if (credentialsPath != null && !credentialsPath.isBlank()) {
            try {
                return java.nio.file.Files.isReadable(Path.of(credentialsPath));
            } catch (SecurityException ex) {
                return false;
            }
        }
        return applicationCredentials != null && !applicationCredentials.isBlank();
    }
}
