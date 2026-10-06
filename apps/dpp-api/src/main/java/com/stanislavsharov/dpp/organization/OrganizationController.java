package com.stanislavsharov.dpp.organization;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/organizations")

public class OrganizationController {

    private final  OrganizationService organizationService;

    public OrganizationController (OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

//    @PostMapping
//    public Organization create ( @RequestBody CreateOrganizationRequest request){
//        return organizationService.create(request.name(), request.slug());
//    }

    @PostMapping
    public ResponseEntity <OrganizationResponse> create (@Valid @RequestBody CreateOrganizationRequest request){
        Organization organization = organizationService.create(request.name(), request.slug());
        OrganizationResponse response = new OrganizationResponse(organization.getId(), organization.getName(), organization.getSlug(), organization.getCreatedAt(), organization.getUpdatedAt());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);

    }
    @GetMapping("/id")
    public ResponseEntity <OrganizationResponse> findById (@PathVariable UUID id){
        Organization organization = organizationService.findById(id);
        OrganizationResponse response =
                new OrganizationResponse(
                        organization.getId(),
                        organization.getName(),
                        organization.getSlug(),
                        organization.getCreatedAt(),
                        organization.getUpdatedAt());
        return ResponseEntity.ok(response);

    }
}
