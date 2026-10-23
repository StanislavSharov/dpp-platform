package com.stanislavsharov.dpp.membership.application;

import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MembershipAuthorizationServiceTest {
    @Mock
    private MembershipRepository repository;
    @InjectMocks
    private MembershipAuthorizationService service;

    private final UUID userId = UUID.randomUUID();
    private final UUID organizationId = UUID.randomUUID();
    private final Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
            userId.toString(), null, List.of());

    @ParameterizedTest(name = "{0} assigns {1}: allowed={2}")
    @CsvSource({
            "OWNER, OWNER, false",
            "OWNER, ADMIN, true",
            "OWNER, EDITOR, true",
            "OWNER, VIEWER, true",
            "ADMIN, OWNER, false",
            "ADMIN, ADMIN, false",
            "ADMIN, EDITOR, true",
            "ADMIN, VIEWER, true",
            "EDITOR, OWNER, false",
            "EDITOR, ADMIN, false",
            "EDITOR, EDITOR, false",
            "EDITOR, VIEWER, false",
            "VIEWER, OWNER, false",
            "VIEWER, ADMIN, false",
            "VIEWER, EDITOR, false",
            "VIEWER, VIEWER, false"
    })
    void enforcesRolePermissions(MembershipRole actorRole, MembershipRole targetRole, boolean allowed) {
        Membership membership = mock(Membership.class);
        when(membership.getRole()).thenReturn(actorRole);
        when(repository.findByUser_IdAndOrganization_Id(userId, organizationId))
                .thenReturn(Optional.of(membership));

        assertEquals(allowed, service.canAddMember(authentication, organizationId, targetRole));

        verify(repository).findByUser_IdAndOrganization_Id(userId, organizationId);
        verifyNoMoreInteractions(repository);
    }

    @ParameterizedTest(name = "Non-member cannot assign {0}")
    @EnumSource(MembershipRole.class)
    void nonMemberCannotAssignAnyRole(MembershipRole targetRole) {
        when(repository.findByUser_IdAndOrganization_Id(userId, organizationId)).thenReturn(Optional.empty());

        assertFalse(service.canAddMember(authentication, organizationId, targetRole));

        verify(repository).findByUser_IdAndOrganization_Id(userId, organizationId);
        verifyNoMoreInteractions(repository);
    }
}
