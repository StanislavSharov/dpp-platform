package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.support.IsolatedApplicationTest;
import com.stanislavsharov.dpp.common.security.jwt.JwtTokenService;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.membership.domain.*;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Testcontainers
class BulkImportIntegrationTest extends IsolatedApplicationTest {
    // Register scheduled tasks without running them: each test explicitly drives the real worker.
    @org.springframework.test.context.bean.override.mockito.MockitoBean(name = "taskScheduler")
    org.springframework.scheduling.TaskScheduler scheduler;
    @org.junit.jupiter.api.io.TempDir
    static java.nio.file.Path storageDirectory;
    @org.springframework.test.context.DynamicPropertySource
    static void storageProperties(org.springframework.test.context.DynamicPropertyRegistry registry) {
        registry.add("app.import.storage-directory", () -> storageDirectory.toString());
    }
    @Autowired BulkImportWorker worker;

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    com.stanislavsharov.dpp.bulkimport.ai.AiMappingClient mappingClient;

    @Test
    void previewReturnsHeadersAndTwoRowsWithoutImporting() throws Exception {
        mvc.perform(multipart("/api/bulk-imports/preview")
                        .file(new MockMultipartFile("file", "sample.csv", "text/csv",
                                "SKU,Model\nA,First\nB,Second\nC,Third".getBytes(StandardCharsets.UTF_8)))
                        .param("organizationId", organizationId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.header.headers[0]").value("SKU"))
                .andExpect(jsonPath("$.rows.length()").value(2));
        assertEquals(0L, products());
    }

    @Test
    void singlePreviewIsReadOnlyAndOrganizationScoped() throws Exception {
        for (UUID requestedOrg : List.of(organizationId, UUID.randomUUID())) {
            var result = mvc.perform(multipart("/api/bulk-imports/single-preview")
                    .file(new MockMultipartFile("file", "sample.csv", "text/csv",
                            "Capacity,Factory\n100.25,00123".getBytes(StandardCharsets.UTF_8)))
                    .file(new MockMultipartFile("mapping", "", "application/json",
                            "{\"Capacity\":\"passport.capacityAh\"}".getBytes(StandardCharsets.UTF_8)))
                    .param("organizationId", requestedOrg.toString())
                    .param("categoryId", categoryId.toString()).param("schemaVersionId", schemaVersionId.toString())
                    .header("Authorization", "Bearer " + token));
            if (requestedOrg.equals(organizationId)) result.andExpect(status().isOk())
                    .andExpect(jsonPath("$.capacityAh").value(100.25)).andExpect(jsonPath("$.Factory").value("00123"));
            else result.andExpect(status().isForbidden());
        }
        assertEquals(0L, products());
    }

    @Test
    void mappingSuggestionUsesServerTargetsAndChecksMembership() throws Exception {
        var columns = Map.of("SKU", List.of("A"));
        org.mockito.Mockito.when(mappingClient.suggest(columns, List.of("product.identifier", "product.name", "passport.capacityAh")))
                .thenReturn(new com.stanislavsharov.dpp.bulkimport.api.dto.AiMappingResponse(
                        List.of(new com.stanislavsharov.dpp.bulkimport.api.dto.AiMappingSuggestion("SKU", "product.identifier")), List.of()));
        var mapper = JsonMapper.builder().build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/bulk-imports/mapping/suggest")
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("organizationId", organizationId, "categoryId", categoryId, "schemaVersionId", schemaVersionId, "columns", columns))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.suggestions[0].target").value("product.identifier"));
        org.mockito.Mockito.verify(mappingClient).suggest(columns,
                List.of("product.identifier", "product.name", "passport.capacityAh"));
        org.mockito.Mockito.clearInvocations(mappingClient);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/bulk-imports/mapping/suggest")
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("organizationId", UUID.randomUUID(), "categoryId", categoryId, "schemaVersionId", schemaVersionId, "columns", columns))))
                .andExpect(status().isForbidden());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/bulk-imports/mapping/suggest")
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content(mapper.writeValueAsString(Map.of("organizationId", organizationId, "categoryId", categoryId, "schemaVersionId", schemaVersionId, "columns", Map.of()))))
                .andExpect(status().isBadRequest());
        org.mockito.Mockito.verifyNoInteractions(mappingClient);
    }

    @Test
    void mappingRejectsMissingVersionAndCategoryMismatchBeforeCallingAi() throws Exception {
        var mapper = JsonMapper.builder().build();
        for (int scenario = 0; scenario < 3; scenario++) {
            var request = new HashMap<String, Object>();
            request.put("organizationId", organizationId);
            request.put("categoryId", scenario == 0 ? UUID.randomUUID() : categoryId);
            if (scenario != 2) request.put("schemaVersionId", scenario == 1 ? UUID.randomUUID() : schemaVersionId);
            request.put("columns", Map.of("Capacity", List.of("100")));
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/bulk-imports/mapping/suggest")
                            .header("Authorization", "Bearer " + token).contentType("application/json")
                            .content(mapper.writeValueAsString(request)))
                    .andExpect(status().is(scenario == 1 ? 404 : 400));
        }
        org.mockito.Mockito.verifyNoInteractions(mappingClient);
    }

    @Container @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");
    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired JwtTokenService tokens;
    @Autowired JdbcTemplate jdbc;
    private UUID organizationId, categoryId, schemaVersionId, userId;
    private String token;
    private TransactionTemplate tx;

    @BeforeEach
    void fixture() {
        tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            var org = new Organization("Import", UUID.randomUUID().toString());
            var category = new ProductCategory(UUID.randomUUID().toString(), "Battery");
            var user = new User(UUID.randomUUID() + "@example.com", "hash");
            user.verifyEmail(Instant.now());
            em.persist(org); em.persist(category); em.persist(user);
            em.persist(new Membership(user, org, MembershipRole.EDITOR));
            var schema = new PassportSchema(category, "battery", "Battery");
            em.persist(schema);
            // String CSV values deliberately do not satisfy this schema: drafts permit them.
            var version = new PassportSchemaVersion(schema, 1, Map.of("type", "object",
                    "required", List.of("capacityAh"), "properties", Map.of("capacityAh", Map.of("type", "number"))));
            em.persist(version); em.flush();
            organizationId = org.getId(); categoryId = category.getId();
            schemaVersionId = version.getId(); userId = user.getId();
        });
        token = tokens.generateAccessToken(userId);
    }

    private ResultActions upload(String csv, UUID schema, UUID org, String bearer) throws Exception {
        var request = multipart("/api/bulk-imports")
                .file(new MockMultipartFile("file", "products.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)))
                .file(new MockMultipartFile("mapping", "", "application/json",
                        "{\"SKU\":\"product.identifier\",\"Model\":\"product.name\"}".getBytes(StandardCharsets.UTF_8)))
                .param("organizationId", org.toString()).param("categoryId", categoryId.toString())
                .param("schemaVersionId", schema.toString());
        if (bearer != null) request.header("Authorization", "Bearer " + bearer);
        return mvc.perform(request);
    }

    private long products() {
        return jdbc.queryForObject("select count(*) from products where organization_id = ?", Long.class, organizationId);
    }

    private UUID submit(String csv) throws Exception {
        String body = upload(csv, schemaVersionId, organizationId, token)
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonMapper.builder().build().readTree(body).get("id").asString());
    }

    private ResultActions getJob(UUID jobId) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/bulk-imports/jobs/{jobId}", jobId)
                .param("organizationId", organizationId.toString()).header("Authorization", "Bearer " + token));
    }

    private java.nio.file.Path jobFile(UUID jobId) {
        return storageDirectory.resolve(jdbc.queryForObject(
                "select file_reference from bulk_import_jobs where id=?", String.class, jobId));
    }

    private void assertNoPassportData() {
        assertEquals(0L, jdbc.queryForObject("select count(*) from passports p join products pr on pr.id=p.product_id where pr.organization_id=?", Long.class, organizationId));
        assertEquals(0L, jdbc.queryForObject("select count(*) from passport_drafts d join passports p on p.id=d.passport_id join products pr on pr.id=p.product_id where pr.organization_id=?", Long.class, organizationId));
    }

    @Test
    void multipartImportCommitsProductsContainersAndUnvalidatedDrafts() throws Exception {
        UUID jobId = submit("Model,SKU,capacityAh,note\nBattery,A,100,\nOther,B,200,test");
        assertEquals(0L, products());
        assertNoPassportData();
        getJob(jobId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("QUEUED"));
        var file = jobFile(jobId);
        assertTrue(java.nio.file.Files.exists(file));
        worker.processNextJob();
        getJob(jobId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.completedAt").isNotEmpty());
        assertFalse(java.nio.file.Files.exists(file));
        assertEquals(2L, products());
        var result = jdbc.queryForList("select pr.id as product_id, p.id as passport_id, d.id as draft_id "
                + "from products pr join passports p on p.product_id=pr.id join passport_drafts d on d.passport_id=p.id "
                + "where pr.organization_id=? order by pr.identifier", organizationId);
        assertEquals(2, result.size());
        for (int index = 0; index < 2; index++) {
            var row = result.get(index);
            UUID product = (UUID) row.get("product_id");
            UUID passport = (UUID) row.get("passport_id");
            UUID draft = (UUID) row.get("draft_id");
            assertEquals(product, jdbc.queryForObject("select product_id from passports where id=?", UUID.class, passport));
            assertEquals(passport, jdbc.queryForObject("select passport_id from passport_drafts where id=?", UUID.class, draft));
            assertEquals(schemaVersionId, jdbc.queryForObject("select schema_version_id from passport_drafts where id=?", UUID.class, draft));
            assertEquals("DRAFT", jdbc.queryForObject("select status from passport_drafts where id=?", String.class, draft));
            assertEquals("DRAFT", jdbc.queryForObject("select status from passports where id=?", String.class, passport));
            var data = JsonMapper.builder().build().readTree(jdbc.queryForObject("select data::text from passport_drafts where id=?", String.class, draft));
            assertEquals(index == 0 ? "100" : "200", data.get("capacityAh").asString());
            assertFalse(data.has("SKU")); assertFalse(data.has("Model"));
        }
        worker.processNextJob();
        assertEquals(2L, products());
    }

    @Test
    void headersEndpointReadsFirstRecordWithoutCreatingAnything() throws Exception {
        mvc.perform(multipart("/api/bulk-imports/headers")
                        .file(new MockMultipartFile("file", "products.csv", "text/csv",
                                " SKU ,Model,capacityAh\n\"unfinished data".getBytes(StandardCharsets.UTF_8)))
                        .param("organizationId", organizationId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.headers[0]").value("SKU"))
                .andExpect(jsonPath("$.headers[1]").value("Model"))
                .andExpect(jsonPath("$.headers[2]").value("capacityAh"))
                .andExpect(jsonPath("$.errors").isEmpty());
        assertEquals(0L, products()); assertNoPassportData();
    }

    @Test
    void headersEndpointReportsValidationErrorsAndChecksMembership() throws Exception {
        mvc.perform(multipart("/api/bulk-imports/headers")
                        .file(new MockMultipartFile("file", "products.csv", "text/csv", "SKU,SKU,".getBytes(StandardCharsets.UTF_8)))
                        .param("organizationId", organizationId.toString()).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.errors[0].code").value("DUPLICATE_HEADER"))
                .andExpect(jsonPath("$.errors[1].code").value("EMPTY_HEADER"));
        jdbc.update("update memberships set role='VIEWER' where user_id=? and organization_id=?", userId, organizationId);
        mvc.perform(multipart("/api/bulk-imports/headers")
                        .file(new MockMultipartFile("file", "products.csv", "text/csv", "SKU,Model".getBytes(StandardCharsets.UTF_8)))
                        .param("organizationId", organizationId.toString()).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        assertEquals(0L, products());
    }

    @Test
    void missingSchemaRejectsSubmissionBeforeCreatingJob() throws Exception {
        upload("SKU,Model\nA,Battery", UUID.randomUUID(), organizationId, token).andExpect(status().isNotFound());
        assertEquals(0L, products()); assertNoPassportData();
        assertEquals(0L, jdbc.queryForObject("select count(*) from bulk_import_jobs where organization_id=?", Long.class, organizationId));
    }

    @Test
    void categoryMismatchRejectsSubmissionBeforeCreatingJob() throws Exception {
        UUID wrongSchema = tx.execute(status -> {
            var category = new ProductCategory(UUID.randomUUID().toString(), "Other"); em.persist(category);
            var schema = new PassportSchema(category, "other", "Other"); em.persist(schema);
            var version = new PassportSchemaVersion(schema, 1, Map.of()); em.persist(version); em.flush();
            return version.getId();
        });
        upload("SKU,Model\nA,Battery", wrongSchema, organizationId, token).andExpect(status().isBadRequest());
        assertEquals(0L, products()); assertNoPassportData();
    }

    @Test
    void conflictInSecondRecordRollsBackFirstProductPassportAndDraft() throws Exception {
        tx.executeWithoutResult(status -> em.persist(new Product(em.find(Organization.class, organizationId),
                em.find(ProductCategory.class, categoryId), "EXISTS", "Existing", null)));
        UUID jobId = submit("SKU,Model\nNEW,First\nEXISTS,Second");
        var file = jobFile(jobId);
        worker.processNextJob();
        getJob(jobId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorCode").value("IMPORT_FAILED"));
        assertTrue(java.nio.file.Files.exists(file));
        assertEquals(1L, products()); assertNoPassportData();
        assertEquals("EXISTS", jdbc.queryForObject("select identifier from products where organization_id=?", String.class, organizationId));
    }

    @Test
    void viewerForeignOrganizationAndAnonymousCannotImport() throws Exception {
        String csv = "SKU,Model\nA,Battery";
        upload(csv, schemaVersionId, UUID.randomUUID(), token).andExpect(status().isForbidden());
        upload(csv, schemaVersionId, organizationId, null).andExpect(status().isUnauthorized());
        jdbc.update("update memberships set role='VIEWER' where user_id=? and organization_id=?", userId, organizationId);
        upload(csv, schemaVersionId, organizationId, token).andExpect(status().isForbidden());
        assertEquals(0L, products()); assertNoPassportData();
    }

    @Test
    void malformedCsvIsAcceptedThenFailsDuringWorkerExecution() throws Exception {
        UUID jobId = submit("SKU,Model\n\"unfinished");
        var file = jobFile(jobId);
        worker.processNextJob();
        getJob(jobId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorCode").value("IMPORT_FAILED"));
        assertEquals(0L, products()); assertNoPassportData();
        assertTrue(java.nio.file.Files.exists(file));
    }

    @Test
    void jobReadIsTenantScopedAndRevokedWritePermissionStopsWorker() throws Exception {
        UUID jobId = submit("SKU,Model\nA,Battery");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/bulk-imports/jobs/{jobId}", jobId)
                        .param("organizationId", UUID.randomUUID().toString()).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/bulk-imports/jobs/{jobId}", jobId)
                        .param("organizationId", organizationId.toString()))
                .andExpect(status().isUnauthorized());
        getJob(UUID.randomUUID()).andExpect(status().isNotFound());
        UUID otherOrganization = tx.execute(status -> {
            var org = new Organization("Other", UUID.randomUUID().toString());
            em.persist(org);
            em.persist(new Membership(em.find(User.class, userId), org, MembershipRole.VIEWER));
            em.flush();
            return org.getId();
        });
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/bulk-imports/jobs/{jobId}", jobId)
                        .param("organizationId", otherOrganization.toString()).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
        jdbc.update("update memberships set role='VIEWER' where user_id=? and organization_id=?", userId, organizationId);
        worker.processNextJob();
        getJob(jobId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorCode").value("IMPORT_ACCESS_DENIED"));
        assertEquals(0L, products()); assertNoPassportData();
        assertTrue(java.nio.file.Files.exists(jobFile(jobId)));
    }
}
