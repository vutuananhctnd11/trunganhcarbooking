package com.example.trunganhcar.service;

import com.example.trunganhcar.dto.DriverAuthResponse;
import com.example.trunganhcar.dto.DriverResponse;
import com.example.trunganhcar.entity.Account;
import com.example.trunganhcar.entity.AuthSession;
import com.example.trunganhcar.enums.Role;
import com.example.trunganhcar.exception.CustomException;
import com.example.trunganhcar.exception.ErrorCode;
import com.example.trunganhcar.repository.AccountRepository;
import com.example.trunganhcar.repository.AuthSessionRepository;
import com.example.trunganhcar.util.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthSessionService {
    private final AuthSessionRepository sessions;
    private final AccountRepository accounts;
    private final JwtTokenProvider jwt;
    private final long refreshLifetimeMs;
    private final SecureRandom random = new SecureRandom();

    public AuthSessionService(AuthSessionRepository sessions, AccountRepository accounts, JwtTokenProvider jwt,
                              @Value("${jwt.refresh-expiration-ms:604800000}") long refreshLifetimeMs) {
        if (refreshLifetimeMs <= 0) {
            throw new IllegalArgumentException("jwt.refresh-expiration-ms must be positive");
        }
        this.sessions = sessions;
        this.accounts = accounts;
        this.jwt = jwt;
        this.refreshLifetimeMs = refreshLifetimeMs;
    }

    @Transactional
    public DriverAuthResponse start(Account account, DriverResponse profile) {
        String refreshToken = generateRefreshToken();
        AuthSession session = sessions.save(new AuthSession(UUID.randomUUID().toString(), account.getId(),
                hash(refreshToken), Instant.now().plusMillis(refreshLifetimeMs)));
        return response(account, profile, session, refreshToken);
    }

    @Transactional
    public DriverAuthResponse refresh(String refreshToken) {
        AuthSession session = findSession(refreshToken)
                .filter(candidate -> candidate.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHORIZED));
        Account account = accounts.findById(session.getAccountId())
                .filter(Account::canAuthenticate)
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHORIZED));
        DriverResponse profile = account.getRole() == Role.ROLE_ADMIN
                ? DriverResponse.fromAdminAccount(account)
                : DriverResponse.fromEntity(account.getDriver());

        String nextRefreshToken = generateRefreshToken();
        session.setRefreshTokenHash(hash(nextRefreshToken));
        return response(account, profile, session, nextRefreshToken);
    }

    @Transactional
    public void logout(String refreshToken) {
        findSession(refreshToken).ifPresent(sessions::delete);
    }

    @Scheduled(fixedDelay = 3_600_000)
    @Transactional
    public void cleanExpiredSessions() {
        sessions.deleteExpiredSessions(Instant.now());
    }

    private Optional<AuthSession> findSession(String refreshToken) {
        if (refreshToken == null || !refreshToken.matches("[A-Za-z0-9_-]{43}")) {
            return Optional.empty();
        }
        String tokenHash = hash(refreshToken);
        return sessions.findByRefreshTokenHash(tokenHash)
                .filter(session -> tokenHash.equals(session.getRefreshTokenHash()));
    }

    private DriverAuthResponse response(Account account, DriverResponse profile, AuthSession session,
                                        String refreshToken) {
        String token = jwt.generateToken(account.getId(), profile.getPhone(), profile.getFullName(),
                account.getRole().name(), session.getId(), session.getExpiresAt());
        return DriverAuthResponse.builder()
                .token(token)
                .refreshToken(refreshToken)
                .driver(profile)
                .build();
    }

    private String generateRefreshToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
