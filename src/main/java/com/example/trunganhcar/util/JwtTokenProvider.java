package com.example.trunganhcar.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
@Slf4j
public class JwtTokenProvider {

    private final SecretKey key;
    private final long expirationMs;

    public JwtTokenProvider(
            @Value("${jwt.secret:}") String secret,
            @Value("${jwt.expiration-ms:604800000}") long expirationMs) { // 7 ngày
        this.key = secret.isBlank() ? Jwts.SIG.HS256.key().build()
                : Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    /**
     * Sinh JWT Token cho người dùng kèm Role
     */
    public String generateToken(Long accountId, String phone, String fullName, String role) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        String normalizedRole = (role != null && !role.isBlank()) ? role : "ROLE_DRIVER";
        if (!normalizedRole.startsWith("ROLE_")) {
            normalizedRole = "ROLE_" + normalizedRole;
        }

        return Jwts.builder()
                .issuer("trunganhcar-accounts")
                .subject(String.valueOf(accountId))
                .claim("phone", phone)
                .claim("name", fullName)
                .claim("role", normalizedRole)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(key)
                .compact();
    }

    /**
     * Sinh JWT Token cho tài xế (mặc định ROLE_DRIVER)
     */
    public String generateToken(Long driverId, String phone, String fullName) {
        return generateToken(driverId, phone, fullName, "ROLE_DRIVER");
    }

    /**
     * Lấy Role từ Token
     */
    public String getRoleFromToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String role = claims.get("role", String.class);
            return (role != null && !role.isBlank()) ? role : "ROLE_DRIVER";
        } catch (Exception e) {
            return "ROLE_DRIVER";
        }
    }

    /**
     * Lấy driverId từ Token
     */
    public Long getAccountIdFromToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer("trunganhcar-accounts")
                .build()
                .parseSignedClaims(token)
                .getPayload();

        return Long.parseLong(claims.getSubject());
    }

    /**
     * Kiểm tra tính hợp lệ của Token
     */
    public boolean validateToken(String token) {
        try {
            getAccountIdFromToken(token);
            return true;
        } catch (Exception e) {
            log.error("Token JWT không hợp lệ: {}", e.getMessage());
            return false;
        }
    }
}

