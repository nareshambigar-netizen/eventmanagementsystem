
package com.eventmanagement.system.security;

import java.util.Arrays;

import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:3000,http://127.0.0.1:5173}")
    private String allowedOrigins;

    @Bean
    public JwtDecoder jwtDecoder() {

        SecretKeySpec secretKey = new SecretKeySpec(
                jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                "HmacSHA256"
        );

        return NimbusJwtDecoder
                .withSecretKey(secretKey)
                .macAlgorithm(
                        org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256
                )
                .build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter authoritiesConverter =
                new JwtGrantedAuthoritiesConverter();

        authoritiesConverter.setAuthoritiesClaimName("authorities");
        authoritiesConverter.setAuthorityPrefix("");

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);

        return converter;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(
                Arrays.stream(allowedOrigins.split(","))
                        .map(String::trim)
                        .filter(origin -> !origin.isEmpty())
                        .toList()
        );

        configuration.setAllowedMethods(
                Arrays.asList(
                        "GET",
                        "POST",
                        "PUT",
                        "DELETE",
                        "PATCH",
                        "OPTIONS"
                )
        );

        configuration.setAllowedHeaders(
                Arrays.asList(
                        "Authorization",
                        "Content-Type",
                        "Accept",
                        "X-Razorpay-Signature",
                        "X-Hub-Signature-256"
                )
        );

        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {

        http
            .cors(cors -> cors.configurationSource(
                    corsConfigurationSource()
            ))

            // Stateless API: CSRF protection is disabled.
            .csrf(csrf -> csrf.disable())

            .sessionManagement(session -> session
                    .sessionCreationPolicy(
                            SessionCreationPolicy.STATELESS
                    )
            )

            .authorizeHttpRequests(auth -> auth

                    // Allow browser preflight requests
                    .requestMatchers(HttpMethod.OPTIONS, "/**")
                    .permitAll()

                    // Public registration, login and password recovery
                    .requestMatchers(
                            "/api/users/register",
                            "/api/users/login",
                            "/api/users/google-login",
                            "/api/users/forgot-password",
                            "/api/users/reset-password"
                    ).permitAll()
                    .requestMatchers("/api/otp/mobile/**").permitAll()

                    // WhatsApp Cloud API webhook
                    .requestMatchers(
                            "/api/whatsapp/webhook",
                            "/api/whatsapp/webhook/**"
                    ).permitAll()

                    // Razorpay and other payment webhooks
                    .requestMatchers(
                            HttpMethod.GET,
                            "/api/participant/payments/webhook",
                            "/api/webhooks/**"
                    ).permitAll()

                    .requestMatchers(
                            HttpMethod.POST,
                            "/api/participant/payments/webhook",
                            "/api/webhooks/**"
                    ).permitAll()

                    // Meta must reach the callback before JWT authentication.
                    .requestMatchers(
                            HttpMethod.GET,
                            "/api/whatsapp/webhook"
                    ).permitAll()
                    .requestMatchers(
                            HttpMethod.POST,
                            "/api/whatsapp/webhook"
                    ).permitAll()

                    // Admin-only feedback operations
                    .requestMatchers(
                            HttpMethod.GET,
                            "/api/feedback/admin/**"
                    ).hasAnyAuthority("ADMIN_SCOPE_PLATFORM", "ADMIN_SCOPE_COLLEGE")

                    // Public catalog and event information
                    .requestMatchers(
                            HttpMethod.GET,
                            "/api/event-categories",
                            "/api/colleges",
                            "/api/events",
                            "/api/events/**",
                            "/api/feedback/event/**",
                            "/api/media/image"
                    ).permitAll()

                    // Authenticated profile and AI assistant access (including awaiting-approval admins)
                    .requestMatchers("/api/profile/**").authenticated()
                    .requestMatchers("/api/ai/**").authenticated()
                    .requestMatchers("/api/youtube/**").authenticated()

                    // Community, notifications, and feedback require Student or approved Admin scope
                    .requestMatchers("/api/notifications/**")
                    .hasAnyAuthority("STUDENT", "ADMIN_SCOPE_PLATFORM", "ADMIN_SCOPE_COLLEGE")
                    .requestMatchers("/api/social/**")
                    .hasAnyAuthority("STUDENT", "ADMIN_SCOPE_PLATFORM", "ADMIN_SCOPE_COLLEGE")
                    .requestMatchers("/api/feedback/**")
                    .hasAnyAuthority("STUDENT", "ADMIN_SCOPE_PLATFORM", "ADMIN_SCOPE_COLLEGE")
                    .requestMatchers("/api/collab/**")
                    .hasAnyAuthority("STUDENT", "ADMIN_SCOPE_PLATFORM", "ADMIN_SCOPE_COLLEGE")

                    // Admin user management
                    .requestMatchers(
                            "/api/users",
                            "/api/users/**"
                    ).hasAnyAuthority("ADMIN_SCOPE_PLATFORM", "ADMIN_SCOPE_COLLEGE")

                    // Admin operations
                    .requestMatchers("/api/admin/**")
                    .hasAnyAuthority("ADMIN_SCOPE_PLATFORM", "ADMIN_SCOPE_COLLEGE")

                    // College admin operations
                    .requestMatchers("/api/college-admin/**")
                    .hasAnyAuthority("ADMIN_SCOPE_PLATFORM", "ADMIN_SCOPE_COLLEGE")

                    // Legacy organizer endpoints are read-only; event creation and changes go through proposals.
                    .requestMatchers(HttpMethod.POST, "/api/organizer/**").denyAll()
                    .requestMatchers(HttpMethod.PUT, "/api/organizer/**").denyAll()

                    // Student event history
                    .requestMatchers("/api/organizer/**")
                    .hasAuthority("STUDENT")

                    // Participant operations
                    .requestMatchers("/api/participant/**")
                    .hasAuthority("STUDENT")

                    // Everything else requires authentication
                    .anyRequest().authenticated()
            )

            .oauth2ResourceServer(oauth2 -> oauth2
                    .jwt(jwt -> jwt
                            .jwtAuthenticationConverter(
                                    jwtAuthenticationConverter()
                            )
                    )
            );

        return http.build();
    }
}
