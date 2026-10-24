package com.stanislavsharov.dpp.membership.api;

import com.stanislavsharov.dpp.common.api.GlobalExceptionHandler;
import com.stanislavsharov.dpp.membership.application.MemberShipService;
import com.stanislavsharov.dpp.membership.application.MembershipAuthorizationService;
import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real method-security proxies, controller and mapper; repositories are isolated from PostgreSQL. */
@SpringJUnitConfig(MembershipReadAuthorizationTest.Config.class)
class MembershipReadAuthorizationTest {
    private static final UUID ACTOR_ID = UUID.randomUUID();
    private static final UUID ORGANIZATION_ID = UUID.randomUUID();
    private static final UUID MEMBERSHIP_ID = UUID.randomUUID();
    @Autowired private MemberShipService service;
    @Autowired private MembershipRepository repository;
    private MockMvc mvc;
    private Membership target;

    @BeforeEach
    void setUp() {
        reset(repository);
        SecurityContextHolder.clearContext();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(ACTOR_ID.toString(), null, List.of()));
        Organization organization = new Organization("Organization", "organization");
        ReflectionTestUtils.setField(organization, "id", ORGANIZATION_ID);
        User otherUser = new User("other@example.com", "password-hash");
        ReflectionTestUtils.setField(otherUser, "id", UUID.randomUUID());
        target = new Membership(otherUser, organization, MembershipRole.VIEWER);
        ReflectionTestUtils.setField(target, "id", MEMBERSHIP_ID);
        mvc = MockMvcBuilders.standaloneSetup(new MembershipController(service, new MembershipMapper()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @AfterEach
    void clearAuthentication() { SecurityContextHolder.clearContext(); }

    private void grantMembership(MembershipRole role) {
        User actor = new User("actor@example.com", "password-hash");
        ReflectionTestUtils.setField(actor, "id", ACTOR_ID);
        Membership actorMembership = new Membership(actor, target.getOrganization(), role);
        when(repository.findByUser_IdAndOrganization_Id(any(UUID.class), any(UUID.class)))
                .thenAnswer(invocation -> actorMembership.getUser().getId().equals(invocation.getArgument(0))
                        && actorMembership.getOrganization().getId().equals(invocation.getArgument(1))
                        ? Optional.of(actorMembership) : Optional.empty());
    }

    @ParameterizedTest
    @EnumSource(value = MembershipRole.class, names = {"OWNER", "ADMIN"})
    void ownerAndAdminCanReadAnotherMembersRecord(MembershipRole role) throws Exception {
        grantMembership(role);
        when(repository.findById(MEMBERSHIP_ID)).thenReturn(Optional.of(target));

        mvc.perform(get("/api/memberships/{id}", MEMBERSHIP_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(MEMBERSHIP_ID.toString()))
                .andExpect(jsonPath("$.organizationId").value(ORGANIZATION_ID.toString()));

        verify(repository).findByUser_IdAndOrganization_Id(ACTOR_ID, ORGANIZATION_ID);
    }

    @ParameterizedTest
    @EnumSource(value = MembershipRole.class, names = {"OWNER", "ADMIN"})
    void ownerAndAdminCanListOrganizationsMembers(MembershipRole role) throws Exception {
        grantMembership(role);
        when(repository.findAllByOrganization_Id(ORGANIZATION_ID)).thenReturn(List.of(target));

        mvc.perform(get("/api/memberships/organization/{id}", ORGANIZATION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(MEMBERSHIP_ID.toString()));

        verify(repository).findByUser_IdAndOrganization_Id(ACTOR_ID, ORGANIZATION_ID);
    }

    @ParameterizedTest
    @EnumSource(value = MembershipRole.class, names = {"EDITOR", "VIEWER"})
    void editorAndViewerCannotReadMembership(MembershipRole role) throws Exception {
        grantMembership(role);
        when(repository.findById(MEMBERSHIP_ID)).thenReturn(Optional.of(target));

        mvc.perform(get("/api/memberships/{id}", MEMBERSHIP_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.userId").doesNotExist());

        verify(repository).findById(MEMBERSHIP_ID);
        verify(repository).findByUser_IdAndOrganization_Id(ACTOR_ID, ORGANIZATION_ID);
    }

    @ParameterizedTest
    @EnumSource(value = MembershipRole.class, names = {"EDITOR", "VIEWER"})
    void editorAndViewerCannotListMembers(MembershipRole role) throws Exception {
        grantMembership(role);

        mvc.perform(get("/api/memberships/organization/{id}", ORGANIZATION_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        verify(repository, never()).findAllByOrganization_Id(any());
        verify(repository).findByUser_IdAndOrganization_Id(ACTOR_ID, ORGANIZATION_ID);
    }

    @Test
    void nonMemberCannotReadRecordOrList() throws Exception {
        when(repository.findById(MEMBERSHIP_ID)).thenReturn(Optional.of(target));

        mvc.perform(get("/api/memberships/{id}", MEMBERSHIP_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.userId").doesNotExist());
        mvc.perform(get("/api/memberships/organization/{id}", ORGANIZATION_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        verify(repository, times(1)).findById(MEMBERSHIP_ID);
        verify(repository, never()).findAllByOrganization_Id(any());
    }

    @ParameterizedTest
    @EnumSource(value = MembershipRole.class, names = {"OWNER", "ADMIN"})
    void privilegedMemberCannotReadAnotherOrganizationsMembers(MembershipRole role) throws Exception {
        grantMembership(role);
        UUID foreignOrganizationId = UUID.randomUUID();
        Organization foreignOrganization = new Organization("Foreign", "foreign");
        ReflectionTestUtils.setField(foreignOrganization, "id", foreignOrganizationId);
        Membership foreignMembership = new Membership(target.getUser(), foreignOrganization, MembershipRole.OWNER);
        UUID foreignMembershipId = UUID.randomUUID();
        when(repository.findById(foreignMembershipId)).thenReturn(Optional.of(foreignMembership));

        mvc.perform(get("/api/memberships/{id}", foreignMembershipId)).andExpect(status().isForbidden());
        mvc.perform(get("/api/memberships/organization/{id}", foreignOrganizationId)).andExpect(status().isForbidden());

        verify(repository, times(2)).findByUser_IdAndOrganization_Id(ACTOR_ID, foreignOrganizationId);
        verify(repository, never()).findAllByOrganization_Id(any());
    }

    @Test
    void missingMembershipDoesNotRevealWhetherRecordExists() throws Exception {
        mvc.perform(get("/api/memberships/{id}", MEMBERSHIP_ID))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        verify(repository, never()).findByUser_IdAndOrganization_Id(any(), any());
    }

    @Test
    void directServiceCallsCannotBypassAuthorization() {
        when(repository.findById(MEMBERSHIP_ID)).thenReturn(Optional.of(target));
        assertThrows(AccessDeniedException.class, () -> service.findById(MEMBERSHIP_ID));
        assertThrows(AccessDeniedException.class, () -> service.findAllByOrganizationId(ORGANIZATION_ID));
        verify(repository, never()).findAllByOrganization_Id(any());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    @Import({MemberShipService.class, MembershipAuthorizationService.class})
    static class Config {
        @Bean MembershipRepository memberships() { return mock(MembershipRepository.class); }
        @Bean UserRepository users() { return mock(UserRepository.class); }
        @Bean OrganizationRepository organizations() { return mock(OrganizationRepository.class); }
    }
}
