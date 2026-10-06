package com.stanislavsharov.dpp.organization;


import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;

    public OrganizationService(OrganizationRepository organizationRepository) {
        this.organizationRepository = organizationRepository;
    }

    public Organization create (String name, String slug){

        if(organizationRepository.existsBySlug(slug)){
            throw new OrganizationAlreadyExistsException(slug);
        }

        Organization organization = new Organization(name, slug);
        return organizationRepository.save(organization);
    }

    public Organization findById (UUID id){

        Optional <Organization> organization = organizationRepository.findById(id);

        if(organization.isEmpty()){
            throw new OrganizationNotFoundException(id);
        }
        return  organization.get();
    }

    public List<Organization> findAll() {
        return organizationRepository.findAll();
    }
}
