package com.example.trunganhcar.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Component
public class JwtTokenProvider {
    private static final String ISSUER = "trunganhcar-accounts";
    private final SecretKey key;
    private final JwtParser parser;
    private final long expirationMs;

    public JwtTokenProvider(
            @Value("${jwt.secret:}") String secret,
            @Value("${jwt.access-expiration-ms:900000}") long expirationMs) {
        if (expirationMs <= 0) {
            throw new IllegalArgumentException("jwt.access-expiration-ms must be positive");
        }
        this.key = secret.isBlank() ? Jwts.SIG.HS256.key().build()
                : Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.parser = Jwts.parser().verifyWith(key).requireIssuer(ISSUER).build();
        this.expirationMs = expirationMs;
    }

    public String generateToken(Long accountId, String phone, String fullName, String role,
                                String sessionId, Instant sessionExpiry) {
        Instant now = Instant.now();
        Instant accessExpiry = now.plusMillis(expirationMs);
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(String.valueOf(accountId))
                .claim("phone", phone)
                .claim("name", fullName)
                .claim("role", role)
                .claim("sid", sessionId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(accessExpiry.isBefore(sessionExpiry) ? accessExpiry : sessionExpiry))
                .signWith(key)
                .compact();
    }

    public AccessToken parseAccessToken(String token) {
        Claims claims = parser.parseSignedClaims(token).getPayload();
        String sessionId = claims.get("sid", String.class);
        if (sessionId == null || sessionId.isBlank() || claims.getExpiration() == null) {
            throw new JwtException("Missing access token claims");
        }
        return new AccessToken(Long.parseLong(claims.getSubject()), sessionId);
    }

    public record AccessToken(Long accountId, String sessionId) {}
}
