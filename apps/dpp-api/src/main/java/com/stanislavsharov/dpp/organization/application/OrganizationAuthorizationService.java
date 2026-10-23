package com.stanislavsharov.dpp.organization.application;

import com.stanislavsharov.dpp.auth.application.AuthService;
import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.user.domain.User;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Configuration
@EnableMethodSecurity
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

    return membership.getRole() == MembershipRole.ADMIN || membership.getRole() == MembershipRole.EDITOR;

}
}
