package com.stanislavsharov.dpp.membership.application;


import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipAlreadyExistsException;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.domain.UserNotFoundException;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class MemberShipService {

    private final  MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;

    public MemberShipService (MembershipRepository membershipRepository,
                              UserRepository userRepository,
                              OrganizationRepository organizationRepository){
        this.membershipRepository = membershipRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Membership addMember (UUID userId, UUID organizationId, MembershipRole role) {
        User user = userRepository.findById(userId).orElseThrow(()-> new UserNotFoundException(userId));
        Organization organization = organizationRepository.findById(organizationId).orElseThrow(()-> new OrganizationNotFoundException(organizationId));

        if(membershipRepository.existsByUser_IdAndOrganization_Id(userId, organizationId)){
            throw new MembershipAlreadyExistsException(userId, organizationId);
        }
        Membership membership = new Membership(user, organization, role);

        return membershipRepository.save(membership);

    }



}
