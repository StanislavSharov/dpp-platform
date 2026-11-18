package com.stanislavsharov.dpp.organization.application;

import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class OrganizationServiceIntegrationTest extends com.stanislavsharov.dpp.support.IsolatedApplicationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private OrganizationService service;

    @MockitoSpyBean
    private OrganizationRepository repository;

    @Autowired private JdbcTemplate jdbc;

    @Autowired
    private UserRepository users;

    @MockitoSpyBean
    private MembershipRepository memberships;

    private User owner;
    private Authentication authentication;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        transactionTemplate =
                new TransactionTemplate(transactionManager);

        jdbc.update("DELETE FROM bulk_import_jobs");
        jdbc.update("DELETE FROM products");
        memberships.deleteAll();
        repository.deleteAll();
        users.deleteAll();
        owner = users.saveAndFlush(new User("owner@example.com", "password-hash"));
        authentication = UsernamePasswordAuthenticationToken.authenticated(owner.getId().toString(), null, List.of());
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deleteRemovesOnlyTargetMembershipsAndKeepsUsers() {
        Organization target = service.create("Target", "target", authentication);
        Organization other = service.create("Other", "other", authentication);
        User member = users.saveAndFlush(new User("member@example.com", "hash"));
        memberships.saveAndFlush(new Membership(member, target, MembershipRole.VIEWER));
        service.delete(target.getId());
        assertFalse(repository.existsById(target.getId()));
        assertTrue(memberships.findAllByOrganization_Id(target.getId()).isEmpty());
        assertEquals(1, memberships.findAllByOrganization_Id(other.getId()).size());
        assertTrue(users.existsById(owner.getId()));
        assertTrue(users.existsById(member.getId()));
    }

    @Test
    void failedOrganizationDeleteRollsBackMembershipDeletion() {
        Organization target = service.create("Target", "target", authentication);
        doAnswer(call -> {
            assertEquals(0, jdbc.queryForObject("select count(*) from memberships where organization_id = ?", Integer.class, target.getId()));
            throw new DataIntegrityViolationException("Simulated organization delete failure");
        }).when(repository).delete(any(Organization.class));
        assertThrows(DataIntegrityViolationException.class, () -> service.delete(target.getId()));
        assertTrue(repository.existsById(target.getId()));
        assertEquals(1, memberships.findAllByOrganization_Id(target.getId()).size());
    }

    @Test
    void productsBlockDeletionWithoutRemovingMemberships() {
        Organization target = service.create("Target", "target", authentication);
        UUID category = UUID.randomUUID();
        jdbc.update("insert into product_categories(id,code,name) values (?, ?, ?)", category, category.toString(), "Category");
        UUID product = UUID.randomUUID();
        jdbc.update("insert into products(id,organization_id,category_id,identifier,name) values (?,?,?,?,?)",
                product, target.getId(), category, "SKU", "Product");
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> service.delete(target.getId())).getStatusCode().value());
        assertEquals(1, memberships.findAllByOrganization_Id(target.getId()).size());
        assertEquals(1, jdbc.queryForObject("select count(*) from products where id = ?", Integer.class, product));
    }

    @Test
    void importJobsBlockDeletionWithoutRemovingMemberships() {
        Organization target = service.create("Target", "target", authentication);
        UUID category = UUID.randomUUID(), schema = UUID.randomUUID(), version = UUID.randomUUID();
        jdbc.update("insert into product_categories(id,code,name) values (?,?,?)", category, category.toString(), "Category");
        jdbc.update("insert into passport_schemas(id,category_id,code,name) values (?,?,?,?)", schema, category, "CODE", "Schema");
        jdbc.update("insert into passport_schema_versions(id,schema_id,version_number,schema_definition) values (?,?,1,'{}'::jsonb)", version, schema);
        jdbc.update("insert into bulk_import_jobs(id,organization_id,created_by,category_id,schema_version_id,mapping,file_reference) values (?,?,?,?,?,'{\"SKU\":\"product.identifier\"}'::jsonb,'test.csv')",
                UUID.randomUUID(), target.getId(), owner.getId(), category, version);
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> service.delete(target.getId())).getStatusCode().value());
        assertTrue(repository.existsById(target.getId()));
        assertEquals(1, memberships.findAllByOrganization_Id(target.getId()).size());
    }

    @Test
    void userWithTwoMembershipsSeesOnlyThoseOrganizations() {
        List<Organization> organizations = createListingFixture();

        assertEquals(java.util.Set.of(organizations.get(0).getId(), organizations.get(1).getId()),
                service.findAll().stream().map(Organization::getId).collect(java.util.stream.Collectors.toSet()));
        assertEquals(2, service.findAll().size());
    }

    @Test
    void anotherUserDoesNotSeeFirstUsersOrganizations() {
        List<Organization> organizations = createListingFixture();
        User other = users.findByEmail("other@example.com").orElseThrow();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(other.getId().toString(), null, List.of()));

        assertEquals(List.of(organizations.get(2).getId()), service.findAll().stream().map(Organization::getId).toList());
    }

    @Test
    void userWithoutMembershipGetsEmptyList() {
        createListingFixture();
        User outsider = users.saveAndFlush(new User("outsider@example.com", "password-hash"));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(outsider.getId().toString(), null, List.of()));

        assertTrue(service.findAll().isEmpty());
    }

    private List<Organization> createListingFixture() {
        Organization first = repository.saveAndFlush(new Organization("First", "first"));
        Organization second = repository.saveAndFlush(new Organization("Second", "second"));
        Organization foreign = repository.saveAndFlush(new Organization("Foreign", "foreign"));
        User other = users.saveAndFlush(new User("other@example.com", "password-hash"));
        memberships.saveAndFlush(new Membership(owner, first, MembershipRole.EDITOR));
        memberships.saveAndFlush(new Membership(owner, second, MembershipRole.VIEWER));
        memberships.saveAndFlush(new Membership(other, foreign, MembershipRole.OWNER));
        return List.of(first, second, foreign);
    }

    @Test
    void membershipFailureRollsBackOrganizationInsert() {
        doAnswer(invocation -> {
            // Force the organization INSERT to reach PostgreSQL before the membership fails.
            repository.flush();
            assertTrue(repository.existsBySlug("rollback"));
            throw new DataIntegrityViolationException("Simulated membership insert failure");
        }).when(memberships).save(any(Membership.class));

        assertThrows(DataIntegrityViolationException.class,
                () -> service.create("Rollback", "rollback", authentication));

        assertFalse(repository.existsBySlug("rollback"));
        assertEquals(0, memberships.count());
        assertTrue(users.existsById(owner.getId()));
    }
    @Test
    void createPersistsOrganization() {

        Organization created =
                service.create("Samsung", "samsung", authentication);

        assertNotNull(created.getId());

        Organization fromDatabase =
                repository.findById(created.getId())
                        .orElseThrow();

        assertEquals("Samsung", fromDatabase.getName());
        assertEquals("samsung", fromDatabase.getSlug());
        assertEquals(0L, fromDatabase.getVersion());
        Membership membership = memberships.findByUser_IdAndOrganization_Id(owner.getId(), created.getId()).orElseThrow();
        assertEquals(MembershipRole.OWNER, membership.getRole());
        assertEquals(1, memberships.count());
        assertEquals(created.getId(), service.findById(created.getId()).getId());
    }
    @Test
    void updateIsPersistedByTransactionalDirtyChecking() {

        Organization created =
                service.create("Samsung", "samsung", authentication);

        UUID id = created.getId();

        service.update(
                id,
                "Samsung Europe",
                "samsung-europe"
        );

        Organization fromDatabase =
                repository.findById(id)
                        .orElseThrow();

        assertEquals(
                "Samsung Europe",
                fromDatabase.getName()
        );

        assertEquals(
                "samsung-europe",
                fromDatabase.getSlug()
        );

        assertEquals(
                1L,
                fromDatabase.getVersion()
        );
    }

    @Test
    void staleUpdateCausesOptimisticLockingFailure() {

        Organization created =
                service.create("Samsung", "samsung", authentication);

        UUID id = created.getId();

        Organization transactionA =
                transactionTemplate.execute(status ->
                        repository.findById(id).orElseThrow()
                );

        Organization transactionB =
                transactionTemplate.execute(status ->
                        repository.findById(id).orElseThrow()
                );

        assertNotNull(transactionA);
        assertNotNull(transactionB);

        assertEquals(0L, transactionA.getVersion());
        assertEquals(0L, transactionB.getVersion());

        transactionA.update(
                "Samsung Europe",
                "samsung-europe"
        );

        transactionTemplate.executeWithoutResult(status ->
                repository.saveAndFlush(transactionA)
        );

        transactionB.update(
                "Samsung Slovakia",
                "samsung-slovakia"
        );

        assertThrows(
                OptimisticLockingFailureException.class,
                () -> transactionTemplate.executeWithoutResult(status ->
                        repository.saveAndFlush(transactionB)
                )
        );

        Organization finalState =
                repository.findById(id).orElseThrow();

        assertEquals(
                "Samsung Europe",
                finalState.getName()
        );

        assertEquals(1L, finalState.getVersion());
    }
}
