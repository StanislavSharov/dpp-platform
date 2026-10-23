package com.stanislavsharov.dpp.membership.application;


import com.stanislavsharov.dpp.membership.domain.*;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.domain.UserNotFoundException;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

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
    @PreAuthorize("@memAuth.canAddMember(authentication, #organizationId, #role)")
    public Membership addMember (UUID userId, UUID organizationId, MembershipRole role) {
        requireId(userId, "userId");
        requireId(organizationId, "organizationId");
        User user = userRepository.findById(userId).orElseThrow(()-> new UserNotFoundException(userId));
        Organization organization = organizationRepository.findById(organizationId).orElseThrow(()-> new OrganizationNotFoundException(organizationId));

        if(membershipRepository.existsByUser_IdAndOrganization_Id(userId, organizationId)){
            throw new MembershipAlreadyExistsException(userId, organizationId);
        }
        Membership membership = new Membership(user, organization, role);

        return membershipRepository.save(membership);

    }

    @Transactional(readOnly = true)
    public Membership findById (UUID userId) {
        requireId(userId, "userId");
        Optional<Membership> membership = membershipRepository.findById(userId);

        if(membership.isEmpty()){
            throw new MembershipNotFoundException(userId);
        }
        return membership.get();

    }

    @Transactional(readOnly = true)
    public List<Membership>  findAllByOrganizationId (UUID organozationId){
        requireId(organozationId, "organozationId");
        return membershipRepository.findAllByOrganization_Id(organozationId);
    }

    @Transactional(readOnly = true)
    public Membership findByUserAndOrganizationId(
            UUID userId,
            UUID organizationId
    ) {
        requireId(userId, "userId");
        requireId(organizationId, "organizationId");
        return membershipRepository
                .findByUser_IdAndOrganization_Id(userId, organizationId)
                .orElseThrow(() -> new MembershipNotFoundException());
    }




}
