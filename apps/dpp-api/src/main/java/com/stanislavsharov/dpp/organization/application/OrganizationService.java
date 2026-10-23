package com.stanislavsharov.dpp.organization.application;


import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.domain.OrganizationAlreadyExistsException;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;

    public OrganizationService(OrganizationRepository organizationRepository) {
        this.organizationRepository = organizationRepository;
    }
    @Transactional
    public Organization create (String name, String slug){

        if(organizationRepository.existsBySlug(slug)){
            throw new OrganizationAlreadyExistsException(slug);
        }

        Organization organization = new Organization(name, slug);
        return organizationRepository.save(organization);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@orgAuth.canFindById(#id, authentication)")
    public Organization findById (UUID id){
        requireId(id, "id");

        Optional <Organization> organization = organizationRepository.findById(id);

        if(organization.isEmpty()){
            throw new OrganizationNotFoundException(id);
        }
        return  organization.get();
    }

    @Transactional(readOnly = true)
    public List<Organization> findAll() {
        return organizationRepository.findAll();
    }

    @Transactional
    @PreAuthorize("@orgAuth.canUpdate(#id, authentication)")
    public Organization update(UUID id, String name, String slug) {
        requireId(id, "id");
        Organization organization = findById(id);

        if (organizationRepository.existsBySlugAndIdNot(slug, id)) {
            throw new OrganizationAlreadyExistsException(slug);
        }

        organization.update(name, slug);
        return organization;
    }

    @Transactional
    @PreAuthorize("@orgAuth.canDelete(#id, authentication)")
    public void delete(UUID id) {
        requireId(id, "id");
        Organization organization = findById(id);
        organizationRepository.delete(organization);
//        organizationRepository.flush();
    }
}
