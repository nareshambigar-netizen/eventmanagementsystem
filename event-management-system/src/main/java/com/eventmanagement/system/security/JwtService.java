
package com.eventmanagement.system.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.security.MessageDigest;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import java.time.Duration;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.eventmanagement.system.entity.User;
import com.eventmanagement.system.repository.UserRepository;

@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;
    private final UserRepository userRepository;
    private final JwtDecoder verificationDecoder;

    public JwtService(
            UserRepository userRepository,
            @Value("${app.jwt.secret}") String secret) {
        this.userRepository = userRepository;

        SecretKey secretKey = new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        );

        this.jwtEncoder = new NimbusJwtEncoder(
                new ImmutableSecret<>(secretKey)
        );
        var decoder = org.springframework.security.oauth2.jwt.NimbusJwtDecoder.withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new JwtTimestampValidator(Duration.ofSeconds(30)));
        this.verificationDecoder = decoder;
    }

    public String generateToken(String email) {

        Instant now = Instant.now();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        List<String> authorities =
                List.of(user.getRole(), "ADMIN_SCOPE_" + (user.getAdminScope() == null ? "NONE" : user.getAdminScope()));

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("event-management-system")
                .subject(email)
                .claim("authorities", authorities)
                .issuedAt(now)
                .expiresAt(now.plus(1, ChronoUnit.HOURS))
                .build();

        JwsHeader header =
                JwsHeader.with(MacAlgorithm.HS256).build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    public String generateMobileVerificationToken(String mobile) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("event-management-system")
                .subject("mobile-verification").claim("purpose", "mobile-verification")
                .claim("mobile", mobile).issuedAt(now).expiresAt(now.plus(15, ChronoUnit.MINUTES)).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    public boolean isMobileVerificationTokenValid(String token, String mobile) {
        if (token == null || token.isBlank() || mobile == null) return false;
        try {
            var decoded = verificationDecoder.decode(token);
            String tokenMobile = decoded.getClaimAsString("mobile");
            return "mobile-verification".equals(decoded.getClaimAsString("purpose"))
                    && tokenMobile != null && MessageDigest.isEqual(tokenMobile.getBytes(StandardCharsets.UTF_8), mobile.getBytes(StandardCharsets.UTF_8));
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }
}
