package com.stanislavsharov.dpp.refreshsession.domain;

import com.stanislavsharov.dpp.user.domain.User;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "refresh_session")
public class RefreshSession {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Column(name = "token_hash", nullable = false, unique = true, length = 255, updatable = false)
    private String tokenHash;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected RefreshSession() {}

    public RefreshSession(User user, String tokenHash, Instant expiresAt) {
        this.user = Objects.requireNonNull(user, "user cannot be null");
        Objects.requireNonNull(tokenHash, "tokenHash cannot be null");
        if (tokenHash.isBlank() || tokenHash.length() > 255) {
            throw new IllegalArgumentException("tokenHash must contain between 1 and 255 characters");
        }
        Objects.requireNonNull(expiresAt, "expiresAt cannot be null");
        if (!expiresAt.isAfter(Instant.now())) {
            throw new IllegalArgumentException("expiresAt must be in the future");
        }
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public void revoke(Instant now) {
        Objects.requireNonNull(now, "now cannot be null");
        if (createdAt != null && now.isBefore(createdAt)) {
            throw new IllegalArgumentException("revokedAt cannot precede createdAt");
        }
        if (revokedAt == null) {
            revokedAt = now;
        }
    }

    public boolean isExpired(Instant now) {
        return !Objects.requireNonNull(now, "now cannot be null").isBefore(expiresAt);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isActive(Instant now) {
        Objects.requireNonNull(now, "now cannot be null");
        return !isRevoked() && !isExpired(now);
    }

    public UUID getId() { return id; }

    public User getUser() { return user; }

    public String getTokenHash() { return tokenHash; }

    public Instant getCreatedAt() { return createdAt; }

    public Instant getExpiresAt() { return expiresAt; }

    public Instant getRevokedAt() { return revokedAt; }

}
