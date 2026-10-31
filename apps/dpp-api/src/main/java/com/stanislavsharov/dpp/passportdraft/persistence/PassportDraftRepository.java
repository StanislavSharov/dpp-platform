package com.stanislavsharov.dpp.passportdraft.persistence;

import com.stanislavsharov.dpp.passportdraft.domain.PassportDraft;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface PassportDraftRepository extends JpaRepository<PassportDraft, UUID> {
    long countByPassport_Id(UUID passportId);
    boolean existsByPassport_Id(UUID passportId);
    boolean existsByPassport_IdAndStatus(UUID passportId, com.stanislavsharov.dpp.passportdraft.domain.DraftStatus status);

    @EntityGraph(attributePaths = {"passport", "schemaVersion"})
    Optional<PassportDraft> findByPassport_Product_Organization_IdAndPassport_IdAndId(
            UUID organizationId, UUID passportId, UUID draftId);

    @EntityGraph(attributePaths = {"passport", "schemaVersion"})
    List<PassportDraft> findAllByPassport_Product_Organization_IdAndPassport_IdOrderByUpdatedAtDesc(
            UUID organizationId, UUID passportId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from PassportDraft d where d.passport.product.organization.id = :organizationId "
            + "and d.passport.id = :passportId and d.id = :draftId")
    Optional<PassportDraft> findForUpdate(@Param("organizationId") UUID organizationId,
                                        @Param("passportId") UUID passportId,
                                        @Param("draftId") UUID draftId);
}
