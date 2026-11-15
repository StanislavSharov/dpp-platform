package com.stanislavsharov.dpp.systemuserroles.persistence;

import com.stanislavsharov.dpp.systemuserroles.domain.SystemRole;
import com.stanislavsharov.dpp.systemuserroles.domain.SystemUserRole;
import com.stanislavsharov.dpp.systemuserroles.domain.SystemUserRoleId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;


public interface SystemUserRoleRepository extends JpaRepository <SystemUserRole, SystemUserRoleId> {

    boolean existsByUser_IdAndRole(UUID userId, SystemRole role);

}
