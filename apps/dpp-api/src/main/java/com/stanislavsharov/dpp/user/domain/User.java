package com.stanislavsharov.dpp.user.domain;


import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 254)
    private String email ;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "first_name", length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @CreationTimestamp
    @Column(nullable = false, name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false, name = "updated_at")
    private Instant updatedAt;


    @Version
    @Column(nullable = false)
    private long version;


    protected User() {}

    public User (String email, String passwordHash){
        Objects.requireNonNull(email,"email cannot be null");
        Objects.requireNonNull(passwordHash,"passwordHash cannot be null");

        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);

        if (normalizedEmail.isBlank()) {
            throw new IllegalArgumentException("email cannot be blank");
        }

        if (passwordHash.isBlank()) {
            throw new IllegalArgumentException("passwordHash cannot be blank");
        }

        this.email = normalizedEmail;
        this.passwordHash = passwordHash;
    }

    public void verifyEmail (Instant now ) {
        Objects.requireNonNull(now);

        if (emailVerifiedAt != null) {
            throw new IllegalStateException("Email already verified");
        }

        this.emailVerifiedAt = now;

    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
