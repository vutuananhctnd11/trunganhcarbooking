package com.example.trunganhcar.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "auth_sessions")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class AuthSession {
    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false)
    private Long accountId;

    @Setter
    @Column(nullable = false, unique = true, length = 64)
    private String refreshTokenHash;

    @Column(nullable = false)
    private Instant expiresAt;
}
