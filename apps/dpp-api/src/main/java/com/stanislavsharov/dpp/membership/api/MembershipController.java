package com.stanislavsharov.dpp.membership.api;

import com.stanislavsharov.dpp.membership.api.dto.MembershipResponse;
import com.stanislavsharov.dpp.membership.application.MemberShipService;
import com.stanislavsharov.dpp.membership.domain.Membership;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.UUID;

@Controller
@RequestMapping("/api/memberships")
public class MembershipController {
    private final MemberShipService memberShipService;
    private final MembershipMapper membershipMapper;

    public MembershipController (MemberShipService memberShipService, MembershipMapper membershipMapper){
        this.membershipMapper = membershipMapper;
        this.memberShipService = memberShipService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<MembershipResponse> findById(UUID id){
        return ResponseEntity.ok(membershipMapper.toResponse(memberShipService.findById(id)));
    }
}
