package com.stanislavsharov.dpp.refreshsession.persistence;

import com.stanislavsharov.dpp.refreshsession.domain.RefreshSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {
    Optional<RefreshSession> findRefreshSessionByTokenHash(String tokenHash);
    List<RefreshSession> findAllByUser_Id (UUID userId);

}
