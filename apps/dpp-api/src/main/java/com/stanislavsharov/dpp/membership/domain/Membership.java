
package com.stanislavsharov.dpp.membership.domain;

import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.user.domain.User;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "memberships")
public class Membership {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private MembershipRole role;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected Membership() {
    }

    public Membership(
            User user,
            Organization organization,
            MembershipRole role
    ) {
        this.user = Objects.requireNonNull(user, "user cannot be null");
        this.organization = Objects.requireNonNull(organization, "organization cannot be null");
        this.role = Objects.requireNonNull(role, "role cannot be null");
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Organization getOrganization() {
        return organization;
    }

    public MembershipRole getRole() {
        return role;
    }

    public void changeRole(MembershipRole role) {
        if (this.role == MembershipRole.OWNER || role == MembershipRole.OWNER) {
            throw new IllegalArgumentException("Ownership cannot be changed through membership CRUD");
        }
        this.role = Objects.requireNonNull(role);
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
