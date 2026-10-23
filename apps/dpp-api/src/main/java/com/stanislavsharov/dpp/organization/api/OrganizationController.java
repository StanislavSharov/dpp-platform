package com.stanislavsharov.dpp.organization.api;

import com.stanislavsharov.dpp.organization.api.dto.CreateOrganizationRequest;
import com.stanislavsharov.dpp.organization.api.dto.OrganizationResponse;
import com.stanislavsharov.dpp.organization.api.dto.UpdateOrganizationRequest;
import com.stanislavsharov.dpp.organization.application.OrganizationService;
import com.stanislavsharov.dpp.organization.domain.Organization;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/organizations")
public class OrganizationController {
    private final OrganizationService organizationService;
    private final OrganizationMapper organizationMapper;

    public OrganizationController(OrganizationService organizationService, OrganizationMapper organizationMapper) {
        this.organizationService = organizationService;
        this.organizationMapper = organizationMapper;
    }

    @PostMapping
    public ResponseEntity<OrganizationResponse> create(@Valid @RequestBody CreateOrganizationRequest request,
                                                       Authentication authentication) {
        Organization organization = organizationService.create(request.name(), request.slug(), authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(organizationMapper.toResponse(organization));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrganizationResponse> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(organizationMapper.toResponse(organizationService.findById(id)));
    }

    @GetMapping
    public ResponseEntity<List<OrganizationResponse>> findAll() {
        return ResponseEntity.ok(organizationMapper.toResponseList(organizationService.findAll()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<OrganizationResponse> update(
            @Valid @RequestBody UpdateOrganizationRequest request,
            @PathVariable UUID id
    ) {
        Organization organization = organizationService.update(id, request.name(), request.slug());
        return ResponseEntity.ok(organizationMapper.toResponse(organization));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        organizationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
