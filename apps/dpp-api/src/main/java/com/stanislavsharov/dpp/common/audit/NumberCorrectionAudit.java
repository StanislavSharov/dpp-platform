package com.stanislavsharov.dpp.common.audit;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import java.time.Instant;
import java.util.UUID;

/** Historical snapshots deliberately have no cascading relationship to the corrected record. */
@Entity
@Immutable
@Table(name = "number_correction_audit")
public class NumberCorrectionAudit {
    public enum TargetType { PRODUCT_BATCH, PRODUCT_ITEM }

    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, updatable = false, length = 30)
    private TargetType targetType;
    @Column(name = "target_id", nullable = false, updatable = false)
    private UUID targetId;
    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;
    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;
    @Column(name = "actor_user_id", nullable = false, updatable = false)
    private UUID actorUserId;
    @Column(name = "old_number", nullable = false, updatable = false, length = 255)
    private String oldNumber;
    @Column(name = "new_number", nullable = false, updatable = false, length = 255)
    private String newNumber;
    @Column(name = "reason", nullable = false, updatable = false, length = 1000)
    private String reason;
    @Column(name = "corrected_at", nullable = false, updatable = false)
    private Instant correctedAt;
    @Column(name = "previous_version", nullable = false, updatable = false)
    private long previousVersion;

    protected NumberCorrectionAudit() {}

    public NumberCorrectionAudit(TargetType targetType, UUID targetId, UUID organizationId, UUID productId,
                                 UUID actorUserId, String oldNumber, String newNumber, String reason, long previousVersion) {
        this.targetType = java.util.Objects.requireNonNull(targetType);
        this.targetId = java.util.Objects.requireNonNull(targetId);
        this.organizationId = java.util.Objects.requireNonNull(organizationId);
        this.productId = java.util.Objects.requireNonNull(productId);
        this.actorUserId = java.util.Objects.requireNonNull(actorUserId);
        this.oldNumber = java.util.Objects.requireNonNull(oldNumber);
        this.newNumber = java.util.Objects.requireNonNull(newNumber);
        this.reason = java.util.Objects.requireNonNull(reason);
        this.previousVersion = previousVersion;
        this.correctedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public TargetType getTargetType() { return targetType; }
    public UUID getTargetId() { return targetId; }
    public UUID getOrganizationId() { return organizationId; }
    public UUID getProductId() { return productId; }
    public UUID getActorUserId() { return actorUserId; }
    public String getOldNumber() { return oldNumber; }
    public String getNewNumber() { return newNumber; }
    public String getReason() { return reason; }
    public Instant getCorrectedAt() { return correctedAt; }
    public long getPreviousVersion() { return previousVersion; }
}
