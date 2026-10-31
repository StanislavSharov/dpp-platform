package com.stanislavsharov.dpp.organization.api;

import com.stanislavsharov.dpp.organization.api.dto.OrganizationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Testcontainers
@Execution(ExecutionMode.SAME_THREAD)
class OrganizationApiIntegrationTest extends com.stanislavsharov.dpp.support.IsolatedApplicationTest {
    private static final String URL = "/api/organizations";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18.6-alpine");

    private MockMvc mvc;
    @Autowired private org.springframework.security.web.FilterChainProxy springSecurityFilterChain;
    @Autowired private com.stanislavsharov.dpp.common.security.jwt.JwtTokenService tokens;
    @Autowired private org.springframework.web.context.WebApplicationContext context;
    @Autowired private com.stanislavsharov.dpp.user.persistence.UserRepository users;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    // No test-level @Transactional: every HTTP request must commit or roll back
    // through the real service proxy. JDBC assertions read committed PostgreSQL data.
    @BeforeEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM memberships");
        jdbc.update("DELETE FROM organizations");
        users.deleteAll();
        var user = new com.stanislavsharov.dpp.user.domain.User("owner@example.com", "test-hash");
        user.verifyEmail(Instant.now());
        UUID userId = users.saveAndFlush(user).getId();
        mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .defaultRequest(get("/").header("Authorization", "Bearer " + tokens.generateAccessToken(userId)))
                .build();
    }

    @Test
    void completeCrudFlowCommitsChangesAndReturnsConsistentResponses() throws Exception {
        OrganizationResponse created = create("DPP Labs", "dpp-labs");
        assertEquals(1, count());
        assertStored(created, 0);

        OrganizationResponse fetched = response(mvc.perform(get(URL + "/{id}", created.id()))
                .andExpect(status().isOk()));
        assertStored(fetched, 0);
        mvc.perform(get(URL)).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(created.id().toString()))
                .andExpect(jsonPath("$[0].name").value("DPP Labs"))
                .andExpect(jsonPath("$[0].slug").value("dpp-labs"));

        OrganizationResponse updated = response(mvc.perform(put(URL + "/{id}", created.id())
                        .contentType(MediaType.APPLICATION_JSON).content(body("DPP Europe", "dpp-europe")))
                .andExpect(status().isOk()));
        assertEquals(created.id(), updated.id());
        assertEquals("DPP Europe", updated.name());
        assertEquals("dpp-europe", updated.slug());
        assertEquals(fetched.createdAt(), updated.createdAt());
        assertTrue(updated.updatedAt().isAfter(fetched.updatedAt()));
        assertStored(updated, 1);
        assertEquals(1, count());

        OrganizationResponse fetchedAfterUpdate = response(mvc.perform(get(URL + "/{id}", created.id()))
                .andExpect(status().isOk()));
        assertStored(fetchedAfterUpdate, 1);
        mvc.perform(delete(URL + "/{id}", created.id()))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        assertEquals(0, count());
        mvc.perform(get(URL)).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get(URL + "/{id}", created.id()))
                .andExpect(apiError(403, "ACCESS_DENIED"));
        mvc.perform(put(URL + "/{id}", created.id()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Deleted", "deleted")))
                .andExpect(apiError(403, "ACCESS_DENIED"));
        mvc.perform(delete(URL + "/{id}", created.id()))
                .andExpect(apiError(403, "ACCESS_DENIED"));
        assertEquals(0, count());

        OrganizationResponse recreated = create("Recreated", "dpp-europe");
        assertNotEquals(created.id(), recreated.id());
        assertStored(recreated, 0);
    }

    @Test
    void findAllReturnsEmptyArray() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void findAllReturnsEveryOrganizationWithoutAssumingDatabaseOrder() throws Exception {
        OrganizationResponse first = create("First", "first");
        OrganizationResponse second = create("Second", "second");
        mvc.perform(get(URL)).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(first.id().toString(), second.id().toString())))
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("First", "Second")))
                .andExpect(jsonPath("$[*].slug", containsInAnyOrder("first", "second")));
    }

    @Test
    void duplicateCreateReturnsConflictAndPreservesExistingRow() throws Exception {
        OrganizationResponse created = create("Original", "dpp-labs");
        DatabaseOrganization original = stored(created.id());
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body("Duplicate", "dpp-labs")))
                .andExpect(apiError(409, "ORGANIZATION_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.message").value("Organization with slug 'dpp-labs' already exists"))
                .andExpect(jsonPath("$", aMapWithSize(4)));
        assertEquals(1, count());
        assertEquals(original, stored(created.id()));
    }

    @Test
    void conflictingUpdateDoesNotChangeEitherOrganization() throws Exception {
        OrganizationResponse first = create("First", "first");
        OrganizationResponse second = create("Second", "second");
        DatabaseOrganization originalFirst = stored(first.id());
        DatabaseOrganization originalSecond = stored(second.id());
        mvc.perform(put(URL + "/{id}", first.id()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Must not persist", "second")))
                .andExpect(apiError(409, "ORGANIZATION_ALREADY_EXISTS"));
        assertEquals(2, count());
        assertEquals(originalFirst, stored(first.id()));
        assertEquals(originalSecond, stored(second.id()));
    }

    @Test
    void updateCanKeepOwnSlugAndUseMaximumFieldLengths() throws Exception {
        OrganizationResponse created = create("n".repeat(255), "s".repeat(100));
        assertStored(created, 0);
        OrganizationResponse updated = response(mvc.perform(put(URL + "/{id}", created.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("u".repeat(255), created.slug())))
                .andExpect(status().isOk()));
        assertEquals(created.slug(), updated.slug());
        assertEquals("u".repeat(255), updated.name());
        assertStored(updated, 1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "PUT", "DELETE"})
    void unknownIdIsForbiddenWithoutMembershipAndDoesNotChangeOtherRecords(String method) throws Exception {
        OrganizationResponse existing = create("Existing", "existing");
        DatabaseOrganization original = stored(existing.id());
        UUID unknownId = UUID.randomUUID();
        mvc.perform(request(HttpMethod.valueOf(method), URL + "/{id}", unknownId)
                        .contentType(MediaType.APPLICATION_JSON).content(body("Missing", "missing")))
                .andExpect(apiError(403, "ACCESS_DENIED"));
        assertEquals(1, count());
        assertEquals(original, stored(existing.id()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "PUT", "DELETE"})
    void invalidUuidReturnsBadRequest(String method) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), URL + "/not-a-uuid")
                        .contentType(MediaType.APPLICATION_JSON).content(body("Invalid", "invalid")))
                .andExpect(apiError(400, "INVALID_PARAMETER"))
                .andExpect(jsonPath("$.message").value("Parameter 'id' must be a valid UUID"));
        assertEquals(0, count());
    }

    @ParameterizedTest
    @MethodSource("invalidFields")
    void invalidFieldsAreRejectedByCreateAndUpdateWithoutDatabaseChanges(String payload, List<String> fields)
            throws Exception {
        OrganizationResponse created = create("Original", "original");
        DatabaseOrganization original = stored(created.id());
        for (var request : List.of(post(URL), put(URL + "/{id}", created.id()))) {
            ResultActions result = mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(apiError(400, "VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors", aMapWithSize(fields.size())));
            for (String field : fields) {
                result.andExpect(jsonPath("$.errors." + field, not(emptyOrNullString())));
            }
            assertEquals(1, count());
            assertEquals(original, stored(created.id()));
        }
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                Arguments.of("{}", List.of("name", "slug")),
                Arguments.of("{\"name\":null,\"slug\":null}", List.of("name", "slug")),
                Arguments.of("{\"name\":\"Valid\"}", List.of("slug")),
                Arguments.of("{\"slug\":\"valid\"}", List.of("name")),
                Arguments.of("{\"name\":\"  \",\"slug\":\"valid\"}", List.of("name")),
                Arguments.of("{\"name\":\"Valid\",\"slug\":\"\"}", List.of("slug")),
                Arguments.of("{\"name\":\"" + "n".repeat(256) + "\",\"slug\":\"valid\"}", List.of("name")),
                Arguments.of("{\"name\":\"Valid\",\"slug\":\"" + "s".repeat(101) + "\"}", List.of("slug"))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "null", "[]", "{\"name\":{},\"slug\":\"valid\"}"})
    void invalidJsonIsRejectedByCreateAndUpdateWithoutDatabaseChanges(String payload) throws Exception {
        OrganizationResponse created = create("Original", "original");
        DatabaseOrganization original = stored(created.id());
        for (var request : List.of(post(URL), put(URL + "/{id}", created.id()))) {
            mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(payload))
                    .andExpect(apiError(400, "INVALID_REQUEST_BODY"));
            assertEquals(1, count());
            assertEquals(original, stored(created.id()));
        }
    }

    @Test
    void unsupportedMethodAndMediaTypeUseStableErrorContract() throws Exception {
        OrganizationResponse created = create("Original", "original");
        DatabaseOrganization original = stored(created.id());
        mvc.perform(patch(URL + "/{id}", created.id()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Changed", "changed")))
                .andExpect(apiError(405, "METHOD_NOT_ALLOWED"))
                .andExpect(header().string("Allow", containsString("PUT")));
        for (var request : List.of(post(URL), put(URL + "/{id}", created.id()))) {
            mvc.perform(request.contentType(MediaType.TEXT_PLAIN).content("invalid content type"))
                    .andExpect(apiError(415, "UNSUPPORTED_MEDIA_TYPE"));
        }
        assertEquals(1, count());
        assertEquals(original, stored(created.id()));
    }

    @Test
    void concurrentUpdatesReturnOneSuccessAndOneOptimisticLockConflict() throws Exception {
        OrganizationResponse created = create("Original", "original");
        List<MvcResult> results = concurrentUpdates(created.id(), created.id(), "first", "second");
        MvcResult winner = results.stream().filter(result -> result.getResponse().getStatus() == 200)
                .findFirst().orElseThrow();
        MvcResult loser = results.stream().filter(result -> result.getResponse().getStatus() == 409)
                .findFirst().orElseThrow();
        apiError(409, "CONCURRENT_MODIFICATION").match(loser);
        OrganizationResponse updated = objectMapper.readValue(winner.getResponse().getContentAsString(), OrganizationResponse.class);
        assertStored(updated, 1);
        assertEquals(1, count());
    }

    @Test
    void concurrentSlugCollisionReturnsDatabaseConflictAndRollsBackLosingUpdate() throws Exception {
        OrganizationResponse first = create("First", "first");
        OrganizationResponse second = create("Second", "second");
        DatabaseOrganization originalFirst = stored(first.id());
        DatabaseOrganization originalSecond = stored(second.id());
        List<MvcResult> results = concurrentUpdates(first.id(), second.id(), "shared-slug", "shared-slug");
        MvcResult winner = results.stream().filter(result -> result.getResponse().getStatus() == 200)
                .findFirst().orElseThrow();
        MvcResult loser = results.stream().filter(result -> result.getResponse().getStatus() == 409)
                .findFirst().orElseThrow();
        apiError(409, "DATA_INTEGRITY_VIOLATION").match(loser);
        OrganizationResponse updated = objectMapper.readValue(winner.getResponse().getContentAsString(), OrganizationResponse.class);
        assertEquals("shared-slug", updated.slug());
        assertStored(updated, 1);
        DatabaseOrganization unchanged = updated.id().equals(first.id()) ? originalSecond : originalFirst;
        assertEquals(unchanged, stored(unchanged.id()));
        assertEquals(2, count());
    }

    private List<MvcResult> concurrentUpdates(UUID firstId, UUID secondId, String firstSlug, String secondSlug)
            throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            Future<MvcResult> first;
            Future<MvcResult> second;
            try (var blocker = dataSource.getConnection()) {
                blocker.setAutoCommit(false);
                // Hold row locks until both HTTP transactions have read the original
                // versions and passed slug checks. Release only when PostgreSQL reports
                // both UPDATE statements waiting; no mocks or timing-based sleeps.
                try {
                    try (var statement = blocker.prepareStatement(
                            "SELECT id FROM organizations WHERE id IN (?, ?) FOR UPDATE")) {
                        statement.setObject(1, firstId);
                        statement.setObject(2, secondId);
                        try (var rows = statement.executeQuery()) {
                            assertTrue(rows.next());
                        }
                    }
                    first = executor.submit(() -> mvc.perform(put(URL + "/{id}", firstId)
                                    .contentType(MediaType.APPLICATION_JSON).content(body("First update", firstSlug)))
                            .andReturn());
                    second = executor.submit(() -> mvc.perform(put(URL + "/{id}", secondId)
                                    .contentType(MediaType.APPLICATION_JSON).content(body("Second update", secondSlug)))
                            .andReturn());
                    await().atMost(Duration.ofSeconds(15)).until(() -> jdbc.queryForObject("""
                            SELECT count(*) FROM pg_stat_activity
                            WHERE datname = current_database()
                              AND pid <> pg_backend_pid()
                              AND wait_event_type = 'Lock'
                              AND lower(query) LIKE 'update organizations%'
                            """, Integer.class) == 2);
                } finally {
                    blocker.rollback();
                }
            }
            return List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
        }
    }

    private OrganizationResponse create(String name, String slug) throws Exception {
        OrganizationResponse created = response(mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(body(name, slug)))
                .andExpect(status().isCreated()));
        assertNotNull(created.id());
        assertEquals(name, created.name());
        assertEquals(slug, created.slug());
        assertNotNull(created.createdAt());
        assertNotNull(created.updatedAt());
        return created;
    }

    private OrganizationResponse response(ResultActions result) throws Exception {
        String json = result.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", aMapWithSize(5)))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readValue(json, OrganizationResponse.class);
    }

    private String body(String name, String slug) {
        return objectMapper.writeValueAsString(Map.of("name", name, "slug", slug));
    }

    private ResultMatcher apiError(int expectedStatus, String code) {
        return result -> {
            status().is(expectedStatus).match(result);
            content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON).match(result);
            jsonPath("$.status").value(expectedStatus).match(result);
            jsonPath("$.code").value(code).match(result);
            jsonPath("$.message", not(emptyOrNullString())).match(result);
            var json = objectMapper.readTree(result.getResponse().getContentAsString());
            Instant timestamp = Instant.parse(json.get("timestamp").asString());
            assertTrue(Duration.between(timestamp, Instant.now()).abs().compareTo(Duration.ofMinutes(1)) < 0);
            if (!code.equals("VALIDATION_FAILED")) {
                jsonPath("$.errors").doesNotExist().match(result);
            }
        };
    }

    private int count() {
        return jdbc.queryForObject("SELECT count(*) FROM organizations", Integer.class);
    }

    private DatabaseOrganization stored(UUID id) {
        return jdbc.queryForObject("""
                SELECT id, name, slug, created_at, updated_at, version
                FROM organizations WHERE id = ?
                """, (row, index) -> new DatabaseOrganization(
                row.getObject("id", UUID.class), row.getString("name"), row.getString("slug"),
                row.getTimestamp("created_at").toInstant(), row.getTimestamp("updated_at").toInstant(),
                row.getLong("version")), id);
    }

    private void assertStored(OrganizationResponse response, long expectedVersion) {
        DatabaseOrganization row = stored(response.id());
        assertEquals(response.id(), row.id());
        assertEquals(response.name(), row.name());
        assertEquals(response.slug(), row.slug());
        assertEquals(expectedVersion, row.version());
        // PostgreSQL timestamps have microsecond precision; Java Instant has nanoseconds.
        assertTrue(Duration.between(response.createdAt(), row.createdAt()).abs().toNanos() < 1_000);
        assertTrue(Duration.between(response.updatedAt(), row.updatedAt()).abs().toNanos() < 1_000);
    }

    private record DatabaseOrganization(UUID id, String name, String slug,
                                        Instant createdAt, Instant updatedAt, long version) {}
}
