package com.stanislavsharov.dpp.systemuserroles.domain;

import com.stanislavsharov.dpp.user.domain.User;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "system_user_roles")
@IdClass(SystemUserRoleId.class)
public class SystemUserRole {

    @Id
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 100, nullable = false)
    private SystemRole role;

    @CreationTimestamp
    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private Instant createdAt;

    protected SystemUserRole() {
    }

    public SystemUserRole(User user, SystemRole role) {
        this.user = Objects.requireNonNull(
                user, "User cannot be null"
        );

        this.role = Objects.requireNonNull(
                role, "System role cannot be null"
        );
    }

    public User getUser() {
        return user;
    }

    public SystemRole getRole() {
        return role;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}