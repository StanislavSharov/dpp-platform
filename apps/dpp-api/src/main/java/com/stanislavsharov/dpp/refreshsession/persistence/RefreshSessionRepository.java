package com.stanislavsharov.dpp.refreshsession.persistence;

import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;

import com.stanislavsharov.dpp.refreshsession.domain.RefreshSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {
    @Modifying
    @Query("update RefreshSession s set s.revokedAt = :now where s.user.id = :userId and s.revokedAt is null")
    int revokeAllByUserId(@Param("userId") UUID userId, @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshSession> findRefreshSessionByTokenHash(String tokenHash);
    List<RefreshSession> findAllByUser_Id (UUID userId);

}
