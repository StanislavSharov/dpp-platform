package com.stanislavsharov.dpp.access;

import com.stanislavsharov.dpp.common.security.CurrentUser;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.systemuserroles.persistence.SystemUserRoleRepository;
import com.stanislavsharov.dpp.systemuserroles.domain.SystemRole;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.security.access.AccessDeniedException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/me")
public class AccessContextController {
    private final UserRepository users;
    private final MembershipRepository memberships;
    private final SystemUserRoleRepository roles;
    public AccessContextController(UserRepository users, MembershipRepository memberships, SystemUserRoleRepository roles) {
        this.users = users; this.memberships = memberships; this.roles = roles;
    }
    public record Identity(UUID id, String email, String firstName, String lastName) {}
    public record OrganizationAccess(UUID organizationId, MembershipRole role, long version) {}
    public record AccessContext(Identity user, boolean systemAdmin, List<OrganizationAccess> memberships) {}
    @GetMapping("/access-context")
    @Transactional(readOnly = true)
    public ResponseEntity<AccessContext> current() {
        UUID id = CurrentUser.id();
        var user = users.findById(id).orElseThrow(() -> new AccessDeniedException("Account unavailable"));
        var access = memberships.findAllByUser_Id(id).stream().map(m ->
            new OrganizationAccess(m.getOrganization().getId(), m.getRole(), m.getVersion())).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new AccessContext(
            new Identity(id, user.getEmail(), user.getFirstName(), user.getLastName()),
            roles.existsByUser_IdAndRole(id, SystemRole.SYSTEM_ADMIN), access));
    }
}
