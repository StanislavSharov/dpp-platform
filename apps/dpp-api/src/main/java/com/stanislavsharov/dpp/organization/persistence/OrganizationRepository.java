package com.stanislavsharov.dpp.organization.persistence;

import com.stanislavsharov.dpp.organization.domain.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

import java.util.UUID;
//створення репозиторію який керує методами
public interface OrganizationRepository extends JpaRepository<Organization, UUID>{
    // FOR UPDATE also blocks FK inserts while dependent records are checked.
    @Query(value = "select * from organizations where id = :id for update", nativeQuery = true)
    Optional<Organization> findByIdForUpdate(@Param("id") UUID id);

    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, UUID id);

    @Query("select m.organization from Membership m where m.user.id = :userId")
    List<Organization> findAllByMemberUserId(@Param("userId") UUID userId);
}
