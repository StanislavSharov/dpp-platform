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
        Organization organization = lockAndAuthorize(organizationId, role);

        if(membershipRepository.existsByUser_IdAndOrganization_Id(userId, organizationId)){
            throw new MembershipAlreadyExistsException(userId, organizationId);
        }
        Membership membership = new Membership(user, organization, role);

        return membershipRepository.save(membership);

    }

    @Transactional(readOnly = true)
    @PreAuthorize("@memAuth.canReadMembership(authentication, #membershipId)")
    public Membership findById (UUID membershipId) {
        requireId(membershipId, "membershipId");
        Optional<Membership> membership = membershipRepository.findById(membershipId);

        if(membership.isEmpty()){
            throw new MembershipNotFoundException(membershipId);
        }
        return membership.get();

    }

    @Transactional(readOnly = true)
    @PreAuthorize("@memAuth.canReadOrganization(authentication, #organizationId)")
    public List<Membership> findAllByOrganizationId (UUID organizationId){
        requireId(organizationId, "organizationId");
        return membershipRepository.findAllByOrganization_Id(organizationId);
    }

    @Transactional(readOnly = true)
    public Membership findByUserAndOrganizationId(
            UUID userId,
            UUID organizationId
    ) {
        requireId(userId, "userId");
        requireId(organizationId, "organizationId");
        if (!userId.equals(com.stanislavsharov.dpp.common.security.CurrentUser.id()))
            throw new org.springframework.security.access.AccessDeniedException("Only your own membership may be read here");
        return membershipRepository
                .findByUser_IdAndOrganization_Id(userId, organizationId)
                .orElseThrow(() -> new MembershipNotFoundException());
    }

    





    @Transactional(readOnly = true)
    public Membership current(UUID organizationId) {
        return findByUserAndOrganizationId(com.stanislavsharov.dpp.common.security.CurrentUser.id(), organizationId);
    }

    // Serialize membership changes per organization, then re-read the actor's database role.
    // This also orders mutations against organization deletion and concurrent actor demotion.
    private Organization lockAndAuthorize(UUID organizationId, MembershipRole targetRole) {
        requireId(organizationId, "organizationId");
        var organization = organizationRepository.findByIdForUpdate(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        var actor = membershipRepository.findByUser_IdAndOrganization_Id(
                com.stanislavsharov.dpp.common.security.CurrentUser.id(), organizationId)
                .orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Membership required"));
        if (!mayManage(actor.getRole(), targetRole))
            throw new org.springframework.security.access.AccessDeniedException("Role cannot manage this membership");
        return organization;
    }

    static boolean mayManage(MembershipRole actor, MembershipRole target) {
        return target != null && target != MembershipRole.OWNER &&
                (actor == MembershipRole.OWNER || (actor == MembershipRole.ADMIN &&
                (target == MembershipRole.EDITOR || target == MembershipRole.VIEWER)));
    }

    @Transactional
    public Membership addByEmail(UUID organizationId, String email, MembershipRole role) {
        var organization = lockAndAuthorize(organizationId, role);
        var user = userRepository.findByEmail(email.strip().toLowerCase(java.util.Locale.ROOT))
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "No registered account with this email"));
        if (membershipRepository.existsByUser_IdAndOrganization_Id(user.getId(), organizationId))
            throw new MembershipAlreadyExistsException(user.getId(), organizationId);
        return membershipRepository.saveAndFlush(new Membership(user, organization, role));
    }

    private Membership target(UUID organizationId, UUID membershipId, long expectedVersion) {
        var member = membershipRepository.findById(membershipId)
                .filter(m -> m.getOrganization().getId().equals(organizationId))
                .orElseThrow(MembershipNotFoundException::new);
        lockAndAuthorize(organizationId, member.getRole());
        if (member.getVersion() != expectedVersion)
            throw new org.springframework.dao.OptimisticLockingFailureException("Membership changed; reload the team");
        return member;
    }

    @Transactional
    public Membership changeRole(UUID organizationId, UUID membershipId, MembershipRole role, long expectedVersion) {
        lockAndAuthorize(organizationId, role);
        var member = target(organizationId, membershipId, expectedVersion);
        member.changeRole(role);
        return membershipRepository.saveAndFlush(member);
    }

    @Transactional
    public void remove(UUID organizationId, UUID membershipId, long expectedVersion) {
        lockAndAuthorize(organizationId, MembershipRole.VIEWER);
        var member = target(organizationId, membershipId, expectedVersion);
        membershipRepository.delete(member);
        membershipRepository.flush();
    }
}
