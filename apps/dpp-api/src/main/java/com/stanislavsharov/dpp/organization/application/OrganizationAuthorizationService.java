package com.stanislavsharov.dpp.organization.application;

import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;


@Service("orgAuth")
public class OrganizationAuthorizationService {
    private final MembershipRepository membershipRepository;
   // private final Authentication authentication;

    public  OrganizationAuthorizationService (MembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;
    }


    public boolean canDelete (UUID organizationId, Authentication authentication) {

    UUID userId = UUID.fromString(authentication.getName());

    Optional<Membership> membershipOptional = membershipRepository.findByUser_IdAndOrganization_Id(userId, organizationId);

    if(membershipOptional.isEmpty()){
        throw new RuntimeException("There is no one user in this organization");
    }

    Membership membership = membershipOptional.get();

    return membership.getRole() == MembershipRole.OWNER;

}

    public boolean canUpdate (UUID organizationId, Authentication authentication) {

        UUID userId = UUID.fromString(authentication.getName());

        Optional<Membership> membershipOptional = membershipRepository.findByUser_IdAndOrganization_Id(userId, organizationId);

        if(membershipOptional.isEmpty()){
            throw new RuntimeException("There is no one user in this organization");
        }

        Membership membership = membershipOptional.get();

        return membership.getRole() == MembershipRole.OWNER ||
                membership.getRole() == MembershipRole.ADMIN;

    }


    public boolean canFindById(UUID organizationId, Authentication authentication) {

        UUID userId = UUID.fromString(authentication.getName());

        Optional<Membership> membershipOptional = membershipRepository.findByUser_IdAndOrganization_Id(userId, organizationId);

        if(membershipOptional.isEmpty()){
            throw new RuntimeException("There is no one user in this organization");
        }

        Membership membership = membershipOptional.get();

        return membership.getRole() == MembershipRole.OWNER ||
                membership.getRole() == MembershipRole.EDITOR ||
                membership.getRole() == MembershipRole.ADMIN;;

    }


}
