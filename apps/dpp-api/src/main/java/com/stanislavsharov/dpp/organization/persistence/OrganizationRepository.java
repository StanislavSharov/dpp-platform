package com.stanislavsharov.dpp.organization.persistence;

import com.stanislavsharov.dpp.organization.domain.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
//створення репозиторію який керує методами
public interface OrganizationRepository extends JpaRepository<Organization, UUID>{

    boolean existsBySlug(String slug);
    boolean existsBySlugAndIdNot(String slug, UUID id);
}
