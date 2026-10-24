package com.stanislavsharov.dpp.organization.application;


import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.domain.OrganizationAlreadyExistsException;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.domain.UserNotFoundException;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import com.stanislavsharov.dpp.auth.domain.InvalidCredentialsException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final MembershipRepository membershipRepository;

    public OrganizationService(OrganizationRepository organizationRepository,
                               UserRepository userRepository, MembershipRepository membershipRepository) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
    }
    @Transactional
    public Organization create (String name, String slug,  Authentication authentication){

        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken || authentication.getName() == null) {
            throw new InvalidCredentialsException();
        }
        UUID userId;
        try {
            userId = UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException exception) {
            throw new InvalidCredentialsException();
        }
        requireId(userId, "userId");

        if(organizationRepository.existsBySlug(slug)){
            throw new OrganizationAlreadyExistsException(slug);
        }
        User owner = userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
        Organization organization = organizationRepository.save(new Organization(name, slug));
        membershipRepository.save(new Membership(owner, organization, MembershipRole.OWNER));
        return organization;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@orgAuth.canFindById(#id, authentication)")
    public Organization findById (UUID id){
        requireId(id, "id");

        Optional <Organization> organization = organizationRepository.findById(id);

        if(organization.isEmpty()){
            throw new OrganizationNotFoundException(id);
        }
        return  organization.get();
    }

    @Transactional(readOnly = true)
    public List<Organization> findAll() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken || authentication.getName() == null) {
            throw new InvalidCredentialsException();
        }
        UUID userId;
        try {
            userId = UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException exception) {
            throw new InvalidCredentialsException();
        }
        requireId(userId, "userId");
        return organizationRepository.findAllByMemberUserId(userId);
    }

    @Transactional
    @PreAuthorize("@orgAuth.canUpdate(#id, authentication)")
    public Organization update(UUID id, String name, String slug) {
        requireId(id, "id");
        Organization organization = findById(id);

        if (organizationRepository.existsBySlugAndIdNot(slug, id)) {
            throw new OrganizationAlreadyExistsException(slug);
        }

        organization.update(name, slug);
        return organization;
    }

    @Transactional
    @PreAuthorize("@orgAuth.canDelete(#id, authentication)")
    public void delete(UUID id) {
        requireId(id, "id");
        Organization organization = findById(id);
        organizationRepository.delete(organization);
//        organizationRepository.flush();
    }
}
