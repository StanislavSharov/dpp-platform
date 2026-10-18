package com.stanislavsharov.dpp.membership.api;

import com.stanislavsharov.dpp.membership.api.dto.CreateMembershipRequest;
import com.stanislavsharov.dpp.membership.api.dto.MembershipResponse;
import com.stanislavsharov.dpp.membership.application.MemberShipService;
import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.organization.api.dto.CreateOrganizationRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.Member;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/memberships")
public class MembershipController {
    private final MemberShipService memberShipService;
    private final MembershipMapper membershipMapper;

    public MembershipController (MemberShipService memberShipService, MembershipMapper membershipMapper){
        this.membershipMapper = membershipMapper;
        this.memberShipService = memberShipService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<MembershipResponse> findById(@PathVariable UUID id){
        return ResponseEntity.ok(membershipMapper.toResponse(memberShipService.findById(id)));
    }

    @PostMapping
    public ResponseEntity<MembershipResponse> addMember(
            @Valid @RequestBody CreateMembershipRequest request
    ) {
        Membership membership = memberShipService.addMember(
                request.userId(),
                request.organizationId(),
                request.role()
        );

        MembershipResponse response =
                membershipMapper.toResponse(membership);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
    @GetMapping("/organization/{organizationId}")
    public ResponseEntity<List<MembershipResponse>> findAllByOrganizationId (@PathVariable UUID organizationId) {
    return ResponseEntity.ok(membershipMapper.toResponseList(memberShipService.findAllByOrganizationId(organizationId)));
    }

}
