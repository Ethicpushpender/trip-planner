package com.anandutsav.planner.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
@EnableJpaRepositories(basePackages = "com.anandutsav.planner.repo", considerNestedRepositories = true)
public class SecurityConfig {

    /** The authenticated principal placed in the security context for every request with a valid token. */
    public record AuthUser(Long id, String email) {}

    @Component
    public static class JwtService {
        private static final Logger log = LoggerFactory.getLogger(JwtService.class);
        private final SecretKey key;
        private final Duration expiry;

        public JwtService(@Value("${app.jwt.secret:}") String secret, @Value("${app.jwt.expiry-hours:24}") long expiryHours) {
            byte[] bytes;
            if (secret == null || secret.isBlank()) {
                bytes = new byte[48];
                new SecureRandom().nextBytes(bytes);
                log.warn("JWT_SECRET is not set: using a random signing key, so logins will not survive a restart. Set JWT_SECRET (32+ characters) in production.");
            } else {
                bytes = secret.getBytes(StandardCharsets.UTF_8);
                if (bytes.length < 32) throw new IllegalStateException("JWT_SECRET must be at least 32 characters long.");
            }
            this.key = Keys.hmacShaKeyFor(bytes);
            this.expiry = Duration.ofHours(expiryHours);
        }

        public String issue(Long userId, String email) {
            Instant now = Instant.now();
            return Jwts.builder().subject(String.valueOf(userId)).claim("email", email)
                    .issuedAt(Date.from(now)).expiration(Date.from(now.plus(expiry))).signWith(key).compact();
        }

        /** Returns the principal for a valid token, or null. */
        public AuthUser verify(String token) {
            try {
                var claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
                return new AuthUser(Long.valueOf(claims.getSubject()), claims.get("email", String.class));
            } catch (RuntimeException e) {
                return null;
            }
        }
    }

    @Component
    public static class JwtAuthFilter extends OncePerRequestFilter {
        private final JwtService jwt;

        public JwtAuthFilter(JwtService jwt) { this.jwt = jwt; }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                AuthUser user = jwt.verify(header.substring(7));
                if (user != null) {
                    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
                }
            }
            chain.doFilter(request, response);
        }
    }

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthFilter jwtFilter) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .cors(cors -> {})
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/auth/register", "/api/auth/login", "/api/health").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins}") String origins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(origins.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
