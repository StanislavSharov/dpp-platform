package com.stanislavsharov.dpp.passportdraft;

import com.stanislavsharov.dpp.common.api.GlobalExceptionHandler;
import com.stanislavsharov.dpp.common.jsonschema.JsonSchemaValidator;
import com.stanislavsharov.dpp.membership.domain.*;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.passport.api.*;
import com.stanislavsharov.dpp.passport.application.*;
import com.stanislavsharov.dpp.passport.domain.*;
import com.stanislavsharov.dpp.passport.persistence.PassportRepository;
import com.stanislavsharov.dpp.passportdraft.api.*;
import com.stanislavsharov.dpp.passportdraft.application.*;
import com.stanislavsharov.dpp.passportdraft.domain.*;
import com.stanislavsharov.dpp.passportdraft.persistence.PassportDraftRepository;
import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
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

// Applies migrations only to the disposable PostgreSQL container, then validates JPA mappings.
@org.springframework.boot.autoconfigure.ImportAutoConfiguration(org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration.class)
@DataJpaTest(properties = {"spring.flyway.enabled=true", "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.open-in-view=false", "app.email-verification.cleanup-cron=-"}, showSql = false)
@Testcontainers
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({PassportDraftIntegrationTest.Config.class, PassportDraftService.class, PassportDraftAuthorizationService.class,
        PassportAuthorizationService.class, ProductAuthorizationService.class, PassportService.class})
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
    @Autowired PassportService passportService;
    @Autowired PassportDraftRepository draftRepository;
    @Autowired PassportRepository passportRepository;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoBean MembershipRepository memberships;
    private TransactionTemplate tx;
    private UUID organizationId, passportId, schemaVersionId, foreignOrganizationId, foreignPassportId, userId, freshProductId;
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
            Product fresh = new Product(org, category, "NEW", "Fresh", null);
            em.persist(product);
            em.persist(other);
            em.persist(fresh);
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
            freshProductId = fresh.getId();
        });
        role(MembershipRole.OWNER);
        mvc = MockMvcBuilders.standaloneSetup(
                new PassportDraftController(drafts, new PassportDraftMapper(), new PassportMapper()),
                new ProductPassportDraftController(drafts, new PassportDraftMapper()),
                new PassportController(passportService, new PassportMapper(), new com.stanislavsharov.dpp.passport.qr.QrCodeService(), "https://example.com"))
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

    private Passport current() { return passportService.findById(organizationId, passportId); }

    @Test
    void publicResponseWorksAfterTransactionAndExcludesUnpublishedPassports() throws Exception {
        var publicMvc = MockMvcBuilders.standaloneSetup(new PublicPassportController(passportService, new PassportMapper()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        String path = "/api/public/passports/" + passportId;
        publicMvc.perform(get(path)).andExpect(status().isNotFound());
        PassportDraft draft = create(VALID);
        var validated = drafts.validateDraft(organizationId, passportId, draft.getId(), draft.getVersion());
        publicMvc.perform(get(path)).andExpect(status().isNotFound());
        drafts.publishDraft(organizationId, passportId, draft.getId(), validated.version());
        SecurityContextHolder.clearContext();
        Passport detached = passportService.findPublished(passportId);
        assertTrue(org.hibernate.Hibernate.isInitialized(detached.getProduct()));
        assertTrue(org.hibernate.Hibernate.isInitialized(detached.getPublishedSchemaVersion()));
        publicMvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.publishedData.capacityAh").value(100))
                .andExpect(jsonPath("$.publishedSchemaVersionId").value(schemaVersionId.toString()))
                .andExpect(jsonPath("$.publishedAt").isNotEmpty())
                .andExpect(jsonPath("$.version").doesNotExist())
                .andExpect(jsonPath("$.drafts").doesNotExist());
        publicMvc.perform(get("/api/public/passports/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    private void assertStatus(int expected, org.junit.jupiter.api.function.Executable action) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, action).getStatusCode().value());
    }

    private long validate(PassportDraft draft) {
        DraftValidationResult result = drafts.validateDraft(organizationId, passportId, draft.getId(), draft.getVersion());
        assertTrue(result.valid());
        return result.version();
    }

    private Passport publish(Map<String, Object> data) {
        PassportDraft draft = create(data);
        return drafts.publishDraft(organizationId, passportId, draft.getId(), validate(draft));
    }

    @Test
    void draftCrudAllowsIncompletePayloadsAndLimitsTen() {
        PassportDraft empty = create(Map.of());
        PassportDraft invalid = create(INVALID);
        assertEquals("Working draft", empty.getTitle());
        assertEquals(DraftStatus.DRAFT, empty.getStatus());
        assertNull(empty.getValidatedAt());
        assertNull(current().getPublishedData());
        assertEquals(INVALID, drafts.findById(organizationId, passportId, invalid.getId()).getData());
        for (int i = 2; i < 10; i++) create(Map.of());
        assertStatus(409, () -> create(Map.of()));
        drafts.delete(organizationId, passportId, empty.getId());
        create(Map.of());
        assertEquals(10, draftRepository.countByPassport_Id(passportId));
    }

    @Test
    void invalidValidationIsStructuredAndKeepsDraft() throws Exception {
        PassportDraft draft = create(Map.of());
        mvc.perform(post(url(draft.getId()) + "/validate").param("organizationId", organizationId.toString())
                        .contentType("application/json").content("{\"expectedVersion\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.draftStatus").value("DRAFT"))
                .andExpect(jsonPath("$.errors[0].path").exists())
                .andExpect(jsonPath("$.errors[0].keyword").value("required"))
                .andExpect(jsonPath("$.errors[0].message").isString());
        assertTrue(draftRepository.existsById(draft.getId()));
        assertEquals(PassportStatus.DRAFT, current().getStatus());
        assertNull(current().getPublishedData());
    }

    @Test
    void validationUpdatesDraftAndAggregateAndEditingInvalidatesIt() {
        PassportDraft draft = create(VALID);
        long version = validate(draft);
        assertEquals(1, version);
        PassportDraft validated = drafts.findById(organizationId, passportId, draft.getId());
        assertEquals(DraftStatus.VALIDATED, validated.getStatus());
        assertNotNull(validated.getValidatedAt());
        assertEquals(PassportStatus.VALIDATED, current().getStatus());
        PassportDraft edited = drafts.update(organizationId, passportId, draft.getId(), version, "Changed", INVALID);
        assertEquals(DraftStatus.DRAFT, edited.getStatus());
        assertNull(edited.getValidatedAt());
        assertEquals(draft.getCreatedAt(), edited.getCreatedAt());
        assertEquals(PassportStatus.DRAFT, current().getStatus());
        assertStatus(409, () -> drafts.update(organizationId, passportId, draft.getId(), version, "Stale", VALID));
        assertFalse(drafts.validateDraft(organizationId, passportId, draft.getId(), edited.getVersion()).valid());
    }

    @Test
    void deletingLastValidatedDraftRestoresDraftStatus() {
        PassportDraft first = create(VALID), second = create(VALID);
        validate(first);
        validate(second);
        drafts.delete(organizationId, passportId, first.getId());
        assertEquals(PassportStatus.VALIDATED, current().getStatus());
        drafts.delete(organizationId, passportId, second.getId());
        assertEquals(PassportStatus.DRAFT, current().getStatus());
    }

    @Test
    void publishingRequiresValidatedDraftAndReplacesOnlyCurrentPayload() {
        PassportDraft unvalidated = create(VALID), other = create(INVALID);
        assertStatus(409, () -> drafts.publishDraft(organizationId, passportId, unvalidated.getId(), 0));
        Passport first = drafts.publishDraft(organizationId, passportId, unvalidated.getId(), validate(unvalidated));
        assertEquals(PassportStatus.PUBLISHED, first.getStatus());
        assertEquals(VALID, first.getPublishedData());
        assertEquals(schemaVersionId, first.getPublishedSchemaVersion().getId());
        assertNotNull(first.getPublishedAt());
        assertFalse(draftRepository.existsById(unvalidated.getId()));
        assertTrue(draftRepository.existsById(other.getId()));
        Passport replacement = publish(Map.of("capacityAh", 250));
        assertEquals(Map.of("capacityAh", 250), current().getPublishedData());
        assertTrue(replacement.getVersion() > first.getVersion());
        assertEquals(first.getCreatedAt(), replacement.getCreatedAt());
        assertThrows(UnsupportedOperationException.class, () -> replacement.getPublishedData().clear());
    }

    @Test
    void publishedStatusSurvivesDraftCreateEditValidateAndDelete() {
        publish(VALID);
        PassportDraft draft = create(VALID);
        long version = validate(draft);
        drafts.update(organizationId, passportId, draft.getId(), version, "Changed", INVALID);
        assertEquals(PassportStatus.PUBLISHED, current().getStatus());
        drafts.delete(organizationId, passportId, draft.getId());
        assertEquals(PassportStatus.PUBLISHED, current().getStatus());
        assertEquals(VALID, current().getPublishedData());
    }

    @Test
    void failedRevalidationPreservesPublishedDataAndValidatedDraft() throws Exception {
        publish(VALID);
        Passport before = current();
        PassportDraft selected = create(VALID);
        long version = validate(selected);
        // Simulate persisted data corruption outside the application.
        tx.executeWithoutResult(s -> em.createNativeQuery(
                "update passport_drafts set data = cast(:data as jsonb) where id = :id")
                .setParameter("data", "{\"capacityAh\":-1}").setParameter("id", selected.getId()).executeUpdate());
        mvc.perform(post(url(selected.getId()) + "/publish").param("organizationId", organizationId.toString())
                        .contentType("application/json").content("{\"expectedVersion\":" + version + "}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PASSPORT_DATA_INVALID"));
        assertEquals(before.getPublishedData(), current().getPublishedData());
        assertEquals(before.getPublishedAt(), current().getPublishedAt());
        assertTrue(draftRepository.existsById(selected.getId()));
        assertEquals(DraftStatus.VALIDATED, drafts.findById(organizationId, passportId, selected.getId()).getStatus());
        assertFalse(drafts.validateDraft(organizationId, passportId, selected.getId(), version).valid());
        assertEquals(DraftStatus.DRAFT, drafts.findById(organizationId, passportId, selected.getId()).getStatus());
    }

    @Test
    void deletionFailureRollsBackPublication() {
        publish(VALID);
        Passport before = current();
        PassportDraft selected = create(Map.of("capacityAh", 200));
        long version = validate(selected);
        tx.executeWithoutResult(s -> {
            em.createNativeQuery("CREATE FUNCTION fail_draft_delete() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'test deletion failure'; END $$").executeUpdate();
            em.createNativeQuery("CREATE TRIGGER fail_draft_delete BEFORE DELETE ON passport_drafts FOR EACH ROW EXECUTE FUNCTION fail_draft_delete()").executeUpdate();
        });
        try {
            assertThrows(RuntimeException.class, () -> drafts.publishDraft(organizationId, passportId, selected.getId(), version));
            assertTrue(draftRepository.existsById(selected.getId()));
            assertEquals(before.getPublishedData(), current().getPublishedData());
            assertEquals(before.getPublishedAt(), current().getPublishedAt());
            assertEquals(before.getVersion(), current().getVersion());
        } finally {
            tx.executeWithoutResult(s -> {
                em.createNativeQuery("DROP TRIGGER fail_draft_delete ON passport_drafts").executeUpdate();
                em.createNativeQuery("DROP FUNCTION fail_draft_delete()").executeUpdate();
            });
        }
    }

    @Test
    void tenantAndParentScopedReadsAndMutations() {
        PassportDraft draft = create(VALID);
        assertThrows(PassportDraftNotFoundException.class,
                () -> drafts.findById(organizationId, foreignPassportId, draft.getId()));
        assertStatus(404, () -> drafts.findAll(organizationId, foreignPassportId));
        assertThrows(AccessDeniedException.class,
                () -> drafts.findById(foreignOrganizationId, passportId, draft.getId()));
        assertStatus(404, () -> drafts.update(organizationId, foreignPassportId, draft.getId(), 0, "Bad", VALID));
        assertStatus(404, () -> drafts.delete(organizationId, foreignPassportId, draft.getId()));
        assertStatus(404, () -> drafts.validateDraft(organizationId, foreignPassportId, draft.getId(), 0));
        assertStatus(404, () -> drafts.publishDraft(organizationId, foreignPassportId, draft.getId(), 0));
        assertEquals(1, drafts.findAll(organizationId, passportId).size());
    }

    @ParameterizedTest
    @EnumSource(MembershipRole.class)
    void roleMatrix(MembershipRole role) {
        PassportDraft draft = create(VALID);
        role(role);
        assertEquals(draft.getId(), drafts.findById(organizationId, passportId, draft.getId()).getId());
        if (role == MembershipRole.VIEWER) {
            assertThrows(AccessDeniedException.class, () -> create(VALID));
            assertThrows(AccessDeniedException.class, () -> drafts.update(organizationId, passportId, draft.getId(), 0, "X", VALID));
            assertThrows(AccessDeniedException.class, () -> drafts.delete(organizationId, passportId, draft.getId()));
            assertThrows(AccessDeniedException.class, () -> drafts.validateDraft(organizationId, passportId, draft.getId(), 0));
            assertThrows(AccessDeniedException.class, () -> drafts.publishDraft(organizationId, passportId, draft.getId(), 0));
        } else {
            PassportDraft other = create(Map.of());
            drafts.delete(organizationId, passportId, other.getId());
            PassportDraft updated = drafts.update(organizationId, passportId, draft.getId(), 0, "Updated", VALID);
            long version = validate(updated);
            if (role == MembershipRole.EDITOR) {
                assertThrows(AccessDeniedException.class, () -> drafts.publishDraft(organizationId, passportId, draft.getId(), version));
            } else {
                assertEquals(PassportStatus.PUBLISHED, drafts.publishDraft(organizationId, passportId, draft.getId(), version).getStatus());
            }
        }
    }

    private List<Integer> race(Callable<?> first, Callable<?> second) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1), ready = new CountDownLatch(2);
        java.util.function.Function<Callable<?>, Callable<Integer>> task = action -> () -> {
            authenticate();
            try {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Start timeout");
                action.call();
                return 200;
            } catch (ResponseStatusException exception) {
                return exception.getStatusCode().value();
            } catch (PassportDraftNotFoundException exception) {
                return 404;
            } finally { SecurityContextHolder.clearContext(); }
        };
        try {
            Future<Integer> a = executor.submit(task.apply(first)), b = executor.submit(task.apply(second));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            return List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
        } finally { start.countDown(); executor.shutdownNow(); }
    }

    @Test
    void concurrentCreatesCannotExceedTen() throws Exception {
        for (int i = 0; i < 9; i++) create(Map.of());
        assertEquals(Set.of(200, 409), new HashSet<>(race(() -> create(Map.of()), () -> create(Map.of()))));
        assertEquals(10, draftRepository.countByPassport_Id(passportId));
    }

    @Test
    void concurrentInitialDraftsCreateOneContainer() throws Exception {
        Callable<?> create = () -> drafts.createForProduct(organizationId, freshProductId, schemaVersionId, "First", Map.of());
        assertEquals(List.of(200, 200), race(create, create));
        Passport passport = passportService.findByProductId(organizationId, freshProductId);
        assertEquals(2, draftRepository.countByPassport_Id(passport.getId()));
    }

    @Test
    void failedInitialDraftRollsBackContainerCreation() {
        assertStatus(404, () -> drafts.createForProduct(organizationId, freshProductId, UUID.randomUUID(), "First", Map.of()));
        assertFalse(passportRepository.existsByProduct_Id(freshProductId));
    }

    @Test
    void createRejectsDuplicateWhileGetOrCreateReturnsSameContainer() {
        Passport created = passportService.create(organizationId, freshProductId);
        assertEquals(com.stanislavsharov.dpp.passport.domain.PassportStatus.DRAFT, created.getStatus());
        assertStatus(409, () -> passportService.create(organizationId, freshProductId));
        Passport existing = passportService.getOrCreate(organizationId, freshProductId);
        assertEquals(created.getId(), existing.getId());
        assertEquals(created.getVersion(), existing.getVersion());
        assertEquals(0, draftRepository.countByPassport_Id(created.getId()));
    }

    @Test
    void getOrCreateCreatesMissingContainerWithoutDraftsOrPublication() {
        Passport created = passportService.getOrCreate(organizationId, freshProductId);
        assertEquals(created.getId(), passportService.getOrCreate(organizationId, freshProductId).getId());
        assertNull(created.getPublishedData());
        assertNull(created.getPublishedAt());
        assertEquals(0, draftRepository.countByPassport_Id(created.getId()));
    }

    @Test
    void concurrentValidationAndUpdateCannotLoseValidationState() throws Exception {
        PassportDraft draft = create(VALID);
        assertEquals(Set.of(200, 409), new HashSet<>(race(
                () -> drafts.validateDraft(organizationId, passportId, draft.getId(), 0),
                () -> drafts.update(organizationId, passportId, draft.getId(), 0, "Changed", INVALID))));
        PassportDraft after = drafts.findById(organizationId, passportId, draft.getId());
        assertEquals(1, after.getVersion());
        assertEquals(after.getStatus() == DraftStatus.VALIDATED ? PassportStatus.VALIDATED : PassportStatus.DRAFT,
                current().getStatus());
    }

    @Test
    void concurrentPublicationAndEditAreSerialized() throws Exception {
        PassportDraft draft = create(VALID);
        long version = validate(draft);
        List<Integer> results = race(() -> drafts.publishDraft(organizationId, passportId, draft.getId(), version),
                () -> drafts.update(organizationId, passportId, draft.getId(), version, "Changed", INVALID));
        assertEquals(1, results.stream().filter(code -> code == 200).count());
        assertTrue(results.contains(404) || results.contains(409));
        if (current().hasPublishedData()) {
            assertEquals(VALID, current().getPublishedData());
            assertFalse(draftRepository.existsById(draft.getId()));
        } else {
            assertEquals(PassportStatus.DRAFT, current().getStatus());
            assertEquals(INVALID, drafts.findById(organizationId, passportId, draft.getId()).getData());
        }
    }

    @Test
    void deletionGuardsDraftsAndPublishedState() {
        PassportDraft draft = create(VALID);
        assertStatus(409, () -> passportService.delete(organizationId, passportId));
        long version = validate(draft);
        assertStatus(409, () -> passportService.delete(organizationId, passportId));
        drafts.publishDraft(organizationId, passportId, draft.getId(), version);
        assertStatus(409, () -> passportService.delete(organizationId, passportId));
    }

    @Test
    void httpWorkflowWithClosedPersistenceContext() throws Exception {
        String response = mvc.perform(post("/api/products/" + freshProductId + "/passport-drafts")
                        .param("organizationId", organizationId.toString()).contentType("application/json")
                        .content("{\"schemaVersionId\":\"" + schemaVersionId + "\",\"title\":\"Draft\",\"data\":{\"capacityAh\":100}}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        var json = JsonMapper.builder().build().readTree(response);
        UUID id = UUID.fromString(json.get("id").asText());
        passportId = UUID.fromString(json.get("passportId").asText());
        mvc.perform(post(url(id) + "/validate").param("organizationId", organizationId.toString())
                        .contentType("application/json").content("{\"expectedVersion\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.draftStatus").value("VALIDATED")).andExpect(jsonPath("$.version").value(1));
        mvc.perform(post(url(id) + "/publish").param("organizationId", organizationId.toString())
                        .contentType("application/json").content("{\"expectedVersion\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.publishedData.capacityAh").value(100))
                .andExpect(jsonPath("$.publishedSchemaVersionId").value(schemaVersionId.toString()));
        mvc.perform(get("/api/passports/" + passportId).param("organizationId", organizationId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.publishedData.capacityAh").value(100));
        mvc.perform(post(url(id) + "/submit").param("organizationId", organizationId.toString())
                .contentType("application/json").content("{\"expectedVersion\":0}")).andExpect(status().isNotFound());
        mvc.perform(post("/api/passport-versions").contentType("application/json").content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void requestRequiresVersionAndObjectData() throws Exception {
        PassportDraft draft = create(VALID);
        for (String body : List.of("{}", "{\"expectedVersion\":null}", "{\"expectedVersion\":-1}")) {
            mvc.perform(post(url(draft.getId()) + "/validate").param("organizationId", organizationId.toString())
                    .contentType("application/json").content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(post(url(null)).param("organizationId", organizationId.toString()).contentType("application/json")
                        .content("{\"schemaVersionId\":\"" + schemaVersionId + "\",\"title\":\"Draft\",\"data\":[]}"))
                .andExpect(status().isBadRequest());
    }
}
