package com.stanislavsharov.dpp.organization;


import org.springframework.stereotype.Service;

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
}
