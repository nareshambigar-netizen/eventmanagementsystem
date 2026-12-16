package com.eventmanagement.system.service;

import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.repository.UserRepository;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Service
public class GoogleIdentityService {
    private final UserRepository users;
    private final String clientId;
    private final JwtDecoder verifier;

    public GoogleIdentityService(UserRepository users,
                                 @Value("${spring.security.oauth2.client.registration.google.client-id:}") String clientId) {
        this.users = users;
        this.clientId = clientId == null ? "" : clientId.trim();
        this.verifier = buildVerifier(this.clientId);
    }

    private JwtDecoder buildVerifier(String audience) {
        if (audience.isBlank()) return null;
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs").build();
        OAuth2TokenValidator<Jwt> issuerAndAudience = token ->
                (Arrays.asList("https://accounts.google.com", "accounts.google.com").contains(token.getIssuer() == null ? "" : token.getIssuer().toString())
                        && token.getAudience().contains(audience))
                        ? org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success()
                        : org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(
                                new OAuth2Error("invalid_token", "Google token issuer or audience is invalid.", null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(Duration.ofSeconds(60)), issuerAndAudience));
        return decoder;
    }

    public User authenticateExistingAccount(String credential) {
        if (verifier == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Google sign-in is not configured on this server.");
        final Jwt identity;
        try {
            identity = verifier.decode(credential);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google credential could not be verified.");
        }
        String email = identity.getClaimAsString("email");
        boolean verified = Boolean.TRUE.equals(identity.getClaimAsBoolean("email_verified"));
        String hostedDomain = identity.getClaimAsString("hd");
        boolean googleAuthoritativeEmail = email != null
                && (email.toLowerCase(Locale.ROOT).endsWith("@gmail.com")
                    || (verified && hostedDomain != null && !hostedDomain.isBlank()));
        if (!verified || !googleAuthoritativeEmail) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Use a Google-verified Gmail or Workspace account to sign in.");
        }

        User user = users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Create your EventSphere account first, then choose Google sign-in."));
        if (!"APPROVED".equalsIgnoreCase(user.getAccountStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account is not approved to sign in.");
        }
        return user;
    }
}
