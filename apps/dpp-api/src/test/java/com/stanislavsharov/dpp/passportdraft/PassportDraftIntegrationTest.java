package com.stanislavsharov.dpp.passportdraft;

import com.stanislavsharov.dpp.common.api.GlobalExceptionHandler;
import com.stanislavsharov.dpp.common.jsonschema.JsonSchemaValidator;
import com.stanislavsharov.dpp.membership.domain.*;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.passport.application.*;
import com.stanislavsharov.dpp.passport.domain.*;
import com.stanislavsharov.dpp.passport.persistence.PassportRepository;
import com.stanislavsharov.dpp.passportdraft.api.*;
import com.stanislavsharov.dpp.passportdraft.application.*;
import com.stanislavsharov.dpp.passportdraft.domain.*;
import com.stanislavsharov.dpp.passportdraft.persistence.PassportDraftRepository;
import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import com.stanislavsharov.dpp.passportversion.api.*;
import com.stanislavsharov.dpp.passportversion.application.*;
import com.stanislavsharov.dpp.passportversion.domain.*;
import com.stanislavsharov.dpp.passportversion.persistence.PassportVersionRepository;
import com.stanislavsharov.dpp.product.application.ProductAuthorizationService;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Flyway is disabled: Hibernate creates only the disposable container schema.
@DataJpaTest(properties = {"spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.open-in-view=false", "app.email-verification.cleanup-cron=-"})
@Testcontainers
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({PassportDraftIntegrationTest.Config.class, PassportDraftService.class, PassportDraftAuthorizationService.class,
        PassportAuthorizationService.class, ProductAuthorizationService.class, PassportVersionService.class,
        PassportVersionAuthorizationService.class, PassportService.class})
class PassportDraftIntegrationTest {
    @Container @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    @TestConfiguration
    @EnableMethodSecurity
    static class Config {
        @Bean JsonSchemaValidator validator() {
            return new JsonSchemaValidator(JsonMapper.builder().build());
        }
    }

    @Autowired PassportDraftService drafts;
    @Autowired PassportVersionService versions;
    @Autowired PassportService passportService;
    @Autowired PassportDraftRepository draftRepository;
    @Autowired PassportVersionRepository versionRepository;
    @Autowired PassportRepository passportRepository;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoBean MembershipRepository memberships;
    private TransactionTemplate tx;
    private UUID organizationId, passportId, schemaVersionId, foreignOrganizationId, foreignPassportId, userId;
    private MockMvc mvc;
    private static final Map<String, Object> VALID = Map.of("capacityAh", 100);
    private static final Map<String, Object> INVALID = Map.of("capacityAh", -1);
    private static final Map<String, Object> DEFINITION = Map.of(
            "type", "object", "required", List.of("capacityAh"),
            "properties", Map.of("capacityAh", Map.of("type", "number", "minimum", 1)));

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        userId = UUID.randomUUID();
        tx.executeWithoutResult(status -> {
            Organization org = new Organization("Org", UUID.randomUUID().toString());
            Organization foreign = new Organization("Foreign", UUID.randomUUID().toString());
            em.persist(org);
            em.persist(foreign);
            ProductCategory category = new ProductCategory(UUID.randomUUID().toString(), "Battery");
            em.persist(category);
            Product product = new Product(org, category, "P", "Product", null);
            Product other = new Product(foreign, category, "P", "Other", null);
            em.persist(product);
            em.persist(other);
            Passport passport = new Passport(product);
            Passport foreignPassport = new Passport(other);
            em.persist(passport);
            em.persist(foreignPassport);
            PassportSchema schema = new PassportSchema(category, "SCHEMA", "Schema");
            em.persist(schema);
            PassportSchemaVersion schemaVersion = new PassportSchemaVersion(schema, 1, DEFINITION);
            em.persist(schemaVersion);
            em.flush();
            organizationId = org.getId();
            foreignOrganizationId = foreign.getId();
            passportId = passport.getId();
            foreignPassportId = foreignPassport.getId();
            schemaVersionId = schemaVersion.getId();
        });
        role(MembershipRole.OWNER);
        mvc = MockMvcBuilders.standaloneSetup(
                new PassportDraftController(drafts, new PassportDraftMapper(), new PassportVersionMapper()),
                new PassportVersionController(versions, new PassportVersionMapper()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @AfterEach
    void clearAuthentication() { SecurityContextHolder.clearContext(); }

    private void authenticate() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of()));
    }

    private void role(MembershipRole role) {
        Membership membership = mock(Membership.class);
        when(membership.getRole()).thenReturn(role);
        when(memberships.findByUser_IdAndOrganization_Id(userId, organizationId)).thenReturn(Optional.of(membership));
        authenticate();
    }

    private PassportDraft create(Map<String, Object> data) {
        return drafts.create(organizationId, passportId, schemaVersionId, "  Working draft  ", data);
    }

    private String url(UUID draftId) {
        return "/api/passports/" + passportId + "/drafts" + (draftId == null ? "" : "/" + draftId);
    }

    private void assertStatus(int expected, org.junit.jupiter.api.function.Executable action) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, action).getStatusCode().value());
    }

    @Test
    void savesEmptyAndSchemaInvalidDraftsWithoutChangingPassportOrVersions() {
        PassportDraft empty = create(Map.of());
        PassportDraft invalid = create(INVALID);
        assertEquals("Working draft", empty.getTitle());
        assertEquals(Map.of(), drafts.findById(organizationId, passportId, empty.getId()).getData());
        assertEquals(INVALID, drafts.findById(organizationId, passportId, invalid.getId()).getData());
        assertEquals(2, draftRepository.countByPassport_Id(passportId));
        assertFalse(versionRepository.existsByPassport_Id(passportId));
        assertEquals(PassportStatus.DRAFT, passportRepository.findById(passportId).orElseThrow().getStatus());
    }

    @Test
    void tenthAllowedEleventhRejected() {
        for (int i = 0; i < 10; i++) create(Map.of());
        assertStatus(409, () -> create(Map.of()));
        assertEquals(10, draftRepository.countByPassport_Id(passportId));
    }

    @Test
    void concurrentCreatesCannotExceedTen() throws Exception {
        for (int i = 0; i < 9; i++) create(Map.of());
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2), start = new CountDownLatch(1);
        Callable<Integer> task = () -> {
            authenticate();
            try {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Start timeout");
                create(Map.of());
                return 201;
            } catch (ResponseStatusException exception) {
                return exception.getStatusCode().value();
            } finally { SecurityContextHolder.clearContext(); }
        };
        try {
            Future<Integer> first = executor.submit(task), second = executor.submit(task);
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            assertEquals(Set.of(201, 409), Set.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)));
            assertEquals(10, draftRepository.countByPassport_Id(passportId));
        } finally { start.countDown(); executor.shutdownNow(); }
    }

    @Test
    void updatePreservesIdentityAndRejectsStaleVersion() {
        PassportDraft original = create(Map.of());
        PassportDraft changed = drafts.update(organizationId, passportId, original.getId(), 0, "Renamed", INVALID);
        assertEquals(1, changed.getVersion());
        assertEquals(original.getCreatedAt(), changed.getCreatedAt());
        assertEquals(schemaVersionId, changed.getSchemaVersion().getId());
        assertEquals(INVALID, changed.getData());
        assertStatus(409, () -> drafts.update(organizationId, passportId, original.getId(), 0, "Stale", VALID));
        assertFalse(versionRepository.existsByPassport_Id(passportId));
    }

    @Test
    void concurrentUpdatesUseJpaVersionToPreventLostUpdates() throws Exception {
        PassportDraft original = create(Map.of());
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch loaded = new CountDownLatch(2);
        Callable<Boolean> update = () -> {
            authenticate();
            try {
                tx.executeWithoutResult(s -> {
                    drafts.findById(organizationId, passportId, original.getId());
                    loaded.countDown();
                    try {
                        if (!loaded.await(10, TimeUnit.SECONDS)) throw new AssertionError("Load timeout");
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(exception);
                    }
                    drafts.update(organizationId, passportId, original.getId(), 0,
                            Thread.currentThread().getName(), VALID);
                });
                return true;
            } catch (org.springframework.dao.OptimisticLockingFailureException exception) {
                return false;
            } finally { SecurityContextHolder.clearContext(); }
        };
        try {
            Future<Boolean> first = executor.submit(update), second = executor.submit(update);
            assertNotEquals(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertEquals(1, drafts.findById(organizationId, passportId, original.getId()).getVersion());
        } finally { executor.shutdownNow(); }
    }

    @Test
    void concurrentSubmissionsCreateOnlyOneVersion() throws Exception {
        PassportDraft original = create(VALID);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> submit = () -> {
            authenticate();
            try {
                if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Start timeout");
                drafts.submitDraft(organizationId, passportId, original.getId(), 0);
                return true;
            } catch (PassportDraftNotFoundException exception) {
                return false;
            } finally { SecurityContextHolder.clearContext(); }
        };
        try {
            Future<Boolean> first = executor.submit(submit), second = executor.submit(submit);
            start.countDown();
            assertNotEquals(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertEquals(1, versions.findAll(organizationId, passportId).size());
            assertFalse(draftRepository.existsById(original.getId()));
        } finally { start.countDown(); executor.shutdownNow(); }
    }

    @Test
    void tenantAndParentScopedReadsAndMutations() {
        PassportDraft draft = create(Map.of());
        assertThrows(PassportDraftNotFoundException.class,
                () -> drafts.findById(organizationId, foreignPassportId, draft.getId()));
        assertStatus(404, () -> drafts.findAll(organizationId, foreignPassportId));
        assertThrows(AccessDeniedException.class,
                () -> drafts.findById(foreignOrganizationId, passportId, draft.getId()));
        assertThrows(PassportDraftNotFoundException.class,
                () -> drafts.update(organizationId, foreignPassportId, draft.getId(), 0, "Bad", VALID));
        assertStatus(404, () -> drafts.delete(organizationId, foreignPassportId, draft.getId()));
        assertStatus(404, () -> drafts.submitDraft(organizationId, foreignPassportId, draft.getId(), 0));
        assertEquals(List.of(draft.getId()), drafts.findAll(organizationId, passportId).stream().map(PassportDraft::getId).toList());
    }

    @ParameterizedTest
    @EnumSource(MembershipRole.class)
    void roleMatrix(MembershipRole role) {
        PassportDraft draft = create(VALID);
        role(role);
        assertEquals(draft.getId(), drafts.findById(organizationId, passportId, draft.getId()).getId());
        assertEquals(1, drafts.findAll(organizationId, passportId).size());
        if (role == MembershipRole.VIEWER) {
            assertThrows(AccessDeniedException.class, () -> create(VALID));
            assertThrows(AccessDeniedException.class, () -> drafts.update(organizationId, passportId, draft.getId(), 0, "X", VALID));
            assertThrows(AccessDeniedException.class, () -> drafts.delete(organizationId, passportId, draft.getId()));
            assertThrows(AccessDeniedException.class, () -> drafts.submitDraft(organizationId, passportId, draft.getId(), 0));
        } else {
            PassportDraft other = create(Map.of());
            drafts.delete(organizationId, passportId, other.getId());
            PassportDraft updated = drafts.update(organizationId, passportId, draft.getId(), 0, "Updated", VALID);
            assertNotNull(drafts.submitDraft(organizationId, passportId, draft.getId(), updated.getVersion()).getId());
        }
    }

    @Test
    void invalidSubmissionReturnsStructured422AndPreservesDraft() throws Exception {
        PassportDraft draft = create(INVALID);
        mvc.perform(post(url(draft.getId()) + "/submit").param("organizationId", organizationId.toString())
                        .contentType("application/json").content("{\"expectedVersion\":0}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PASSPORT_DATA_INVALID"))
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.errors[0].path").exists())
                .andExpect(jsonPath("$.errors[0].keyword").value("minimum"))
                .andExpect(jsonPath("$.errors[0].message").isString());
        PassportDraft persisted = drafts.findById(organizationId, passportId, draft.getId());
        assertEquals(INVALID, persisted.getData());
        assertEquals(0, persisted.getVersion());
        assertFalse(versionRepository.existsByPassport_Id(passportId));
    }

    @Test
    void successfulSubmissionDeletesOnlySelectedDraftAndPreservesHistory() {
        PassportVersion historical = versions.create(organizationId, passportId, schemaVersionId, VALID);
        PassportDraft selected = create(VALID), other = create(INVALID);
        assertStatus(409, () -> drafts.submitDraft(organizationId, passportId, selected.getId(), 99));
        PassportVersion result = drafts.submitDraft(organizationId, passportId, selected.getId(), 0);
        assertEquals(2, result.getVersionNumber());
        assertFalse(draftRepository.existsById(selected.getId()));
        assertTrue(draftRepository.existsById(other.getId()));
        assertEquals(List.of(result.getId(), historical.getId()),
                versions.findAll(organizationId, passportId).stream().map(PassportVersion::getId).toList());
        assertEquals(VALID, versions.findById(organizationId, historical.getId()).getData());
        assertEquals(PassportStatus.DRAFT, passportRepository.findById(passportId).orElseThrow().getStatus());
    }

    @Test
    void deletionFailureRollsBackInsertedSnapshot() {
        PassportDraft selected = create(VALID);
        // Test-only trigger in the disposable PostgreSQL database; no Flyway migration runs.
        tx.executeWithoutResult(s -> {
            em.createNativeQuery("CREATE FUNCTION fail_draft_delete() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'test deletion failure'; END $$").executeUpdate();
            em.createNativeQuery("CREATE TRIGGER fail_draft_delete BEFORE DELETE ON passport_drafts FOR EACH ROW EXECUTE FUNCTION fail_draft_delete()").executeUpdate();
        });
        try {
            assertThrows(RuntimeException.class, () -> drafts.submitDraft(organizationId, passportId, selected.getId(), 0));
            assertTrue(draftRepository.existsById(selected.getId()));
            assertFalse(versionRepository.existsByPassport_Id(passportId));
            assertEquals(VALID, drafts.findById(organizationId, passportId, selected.getId()).getData());
        } finally {
            tx.executeWithoutResult(s -> {
                em.createNativeQuery("DROP TRIGGER fail_draft_delete ON passport_drafts").executeUpdate();
                em.createNativeQuery("DROP FUNCTION fail_draft_delete()").executeUpdate();
            });
        }
    }

    @Test
    void directSaveValidatesAndNeverCreatesDrafts() throws Exception {
        String base = "{\"organizationId\":\"" + organizationId + "\",\"passportId\":\"" + passportId
                + "\",\"schemaVersionId\":\"" + schemaVersionId + "\",\"data\":";
        mvc.perform(post("/api/passport-versions").contentType("application/json").content(base + "{\"capacityAh\":-1}}"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("PASSPORT_DATA_INVALID"));
        assertFalse(versionRepository.existsByPassport_Id(passportId));
        mvc.perform(post("/api/passport-versions").contentType("application/json").content(base + "{\"capacityAh\":100}}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.versionNumber").value(1));
        assertEquals(0, draftRepository.countByPassport_Id(passportId));
        assertTrue(versions.validateVersion(organizationId, versions.findLatest(organizationId, passportId).getId()).valid());
    }

    @Test
    void passportWithDraftsCannotBeDeleted() {
        create(Map.of());
        assertStatus(409, () -> passportService.delete(organizationId, passportId));
        assertTrue(passportRepository.existsById(passportId));
    }

    @Test
    void listIsOrderedAndEmptyForExistingPassport() {
        assertTrue(drafts.findAll(organizationId, passportId).isEmpty());
        PassportDraft first = create(Map.of()), second = create(Map.of());
        PassportDraft updated = drafts.update(organizationId, passportId, first.getId(), 0, "Latest", VALID);
        assertEquals(List.of(updated.getId(), second.getId()),
                drafts.findAll(organizationId, passportId).stream().map(PassportDraft::getId).toList());
    }

    @Test
    void requiredExpectedVersionAndObjectPayloadAreEnforced() throws Exception {
        PassportDraft draft = create(VALID);
        mvc.perform(post(url(draft.getId()) + "/submit").param("organizationId", organizationId.toString())
                        .contentType("application/json").content("{}")).andExpect(status().isBadRequest());
        mvc.perform(post(url(draft.getId()) + "/submit").param("organizationId", organizationId.toString())
                        .contentType("application/json").content("{\"expectedVersion\":null}")).andExpect(status().isBadRequest());
        mvc.perform(post(url(null)).param("organizationId", organizationId.toString()).contentType("application/json")
                        .content("{\"schemaVersionId\":\"" + schemaVersionId + "\",\"title\":\"Draft\",\"data\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void httpCrudWorksWithClosedPersistenceContext() throws Exception {
        String response = mvc.perform(post(url(null)).param("organizationId", organizationId.toString())
                        .contentType("application/json").content("{\"schemaVersionId\":\"" + schemaVersionId
                                + "\",\"title\":\"  Draft  \",\"data\":{}}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.title").value("Draft"))
                .andExpect(jsonPath("$.passportId").value(passportId.toString()))
                .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(JsonMapper.builder().build().readTree(response).get("id").asText());
        mvc.perform(get(url(id)).param("organizationId", organizationId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.schemaVersionId").value(schemaVersionId.toString()));
        mvc.perform(put(url(id)).param("organizationId", organizationId.toString()).contentType("application/json")
                        .content("{\"title\":\"Updated\",\"data\":{\"capacityAh\":-1},\"expectedVersion\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        mvc.perform(put(url(id)).param("organizationId", organizationId.toString()).contentType("application/json")
                        .content("{\"title\":\"Stale\",\"data\":{},\"expectedVersion\":0}"))
                .andExpect(status().isConflict());
        mvc.perform(get(url(null)).param("organizationId", organizationId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].title").value("Updated"));
        mvc.perform(delete(url(id)).param("organizationId", organizationId.toString()))
                .andExpect(status().isNoContent());
        mvc.perform(get(url(id)).param("organizationId", organizationId.toString())).andExpect(status().isNotFound());
        assertFalse(versionRepository.existsByPassport_Id(passportId));
    }

    @Test
    void schemaFromAnotherCategoryIsRejected() {
        UUID otherSchema = tx.execute(s -> {
            ProductCategory category = new ProductCategory(UUID.randomUUID().toString(), "Other");
            em.persist(category);
            PassportSchema schema = new PassportSchema(category, "OTHER", "Other");
            em.persist(schema);
            PassportSchemaVersion version = new PassportSchemaVersion(schema, 1, DEFINITION);
            em.persist(version);
            em.flush();
            return version.getId();
        });
        assertThrows(com.stanislavsharov.dpp.common.api.InvalidParameterException.class,
                () -> drafts.create(organizationId, passportId, otherSchema, "Draft", VALID));
        assertThrows(com.stanislavsharov.dpp.common.api.InvalidParameterException.class,
                () -> versions.create(organizationId, passportId, otherSchema, VALID));
        assertEquals(0, draftRepository.countByPassport_Id(passportId));
        assertFalse(versionRepository.existsByPassport_Id(passportId));
    }
}
