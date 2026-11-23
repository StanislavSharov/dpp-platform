package com.stanislavsharov.dpp.membership.api;

import com.stanislavsharov.dpp.membership.api.dto.MembershipResponse;
import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.user.domain.User;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class MembershipMapper {



    public MembershipResponse toResponse(Membership membership){
        return new MembershipResponse( membership.getId(),
                membership.getUser().getId(),
                membership.getOrganization().getId(),
                membership.getRole(),
                membership.getCreatedAt(),
                membership.getUpdatedAt(), membership.getUser().getEmail(), membership.getVersion());

    }
    public List<MembershipResponse> toResponseList(
            List<Membership> memberships
    ) {
        List<MembershipResponse> responses = new ArrayList<>();

        for (Membership membership : memberships) {
            responses.add(toResponse(membership));
        }

        return responses;
    }
}
