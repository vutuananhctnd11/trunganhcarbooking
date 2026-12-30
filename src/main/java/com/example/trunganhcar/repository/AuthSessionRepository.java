package com.example.trunganhcar.repository;

import com.example.trunganhcar.entity.AuthSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface AuthSessionRepository extends JpaRepository<AuthSession, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AuthSession> findByRefreshTokenHash(String refreshTokenHash);

    boolean existsByIdAndAccountIdAndExpiresAtAfter(String id, Long accountId, Instant now);

    @Modifying
    @Query("delete from AuthSession s where s.expiresAt <= :now")
    void deleteExpiredSessions(@Param("now") Instant now);
}
