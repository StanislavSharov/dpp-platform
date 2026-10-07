package com.stanislavsharov.dpp.organization.api;

import com.stanislavsharov.dpp.organization.api.dto.OrganizationResponse;
import com.stanislavsharov.dpp.organization.domain.Organization;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class OrganizationMapper {
    public OrganizationResponse toResponse(Organization organization) {
        return new OrganizationResponse(
                organization.getId(),
                organization.getName(),
                organization.getSlug(),
                organization.getCreatedAt(),
                organization.getUpdatedAt()
        );
    }

    public List<OrganizationResponse> toResponseList(List<Organization> organizations) {
        return organizations.stream().map(this::toResponse).toList();
    }
}
