package com.stanislavsharov.dpp.organization.api;

import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.domain.OrganizationAlreadyExistsException;
import com.stanislavsharov.dpp.organization.domain.OrganizationNotFoundException;
import com.stanislavsharov.dpp.common.api.GlobalExceptionHandler;
import com.stanislavsharov.dpp.organization.application.OrganizationService;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Instant;
import java.util.UUID;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class OrganizationControllerTest {
    private static final UUID ID = UUID.fromString("a735792c-5ae6-4b0b-8134-fc7ef8b4abb8");
    private static final String URL = "/api/organizations/" + ID;
    private static final String BODY = "{\"name\":\"Updated\",\"slug\":\"updated\"}";
    private OrganizationService service;
    private LocalValidatorFactoryBean validator;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(OrganizationService.class);
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new OrganizationController(service, new OrganizationMapper()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .alwaysExpect(result -> {
                    if (result.getResponse().getStatus() >= 400) {
                        jsonPath("$.status").value(result.getResponse().getStatus()).match(result);
                        jsonPath("$.code", matchesPattern("[A-Z_]+")).match(result);
                        jsonPath("$.message", not(emptyOrNullString())).match(result);
                        String timestamp = JsonPath.read(result.getResponse().getContentAsString(), "$.timestamp");
                        Instant.parse(timestamp);
                    }
                })
                .build();
    }

    @AfterEach
    void tearDown() {
        validator.close();
    }

    @Test
    void updateReturnsOrganizationResponse() throws Exception {
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(ID);
        when(organization.getName()).thenReturn("Updated");
        when(organization.getSlug()).thenReturn("updated");
        when(organization.getCreatedAt()).thenReturn(Instant.parse("2026-01-01T00:00:00Z"));
        when(organization.getUpdatedAt()).thenReturn(Instant.parse("2026-01-02T00:00:00Z"));
        when(service.update(ID, "Updated", "updated")).thenReturn(organization);

        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.name").value("Updated"))
                .andExpect(jsonPath("$.slug").value("updated"))
                .andExpect(jsonPath("$.createdAt").value("2026-01-01T00:00:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-01-02T00:00:00Z"));
    }

    @Test
    void deleteReturnsNoContentThenNotFoundOnRepeatedRequest() throws Exception {
        doNothing().doThrow(new OrganizationNotFoundException(ID)).when(service).delete(ID);

        mvc.perform(delete(URL)).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(delete(URL)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORGANIZATION_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Organization not found: " + ID));
        verify(service, times(2)).delete(ID);
    }

    @Test
    void updateMissingOrganizationReturnsNotFound() throws Exception {
        when(service.update(ID, "Updated", "updated")).thenThrow(new OrganizationNotFoundException(ID));

        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORGANIZATION_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Organization not found: " + ID));
    }

    @Test
    void updateDuplicateSlugReturnsConflict() throws Exception {
        when(service.update(ID, "Updated", "updated"))
                .thenThrow(new OrganizationAlreadyExistsException("updated"));

        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Organization with slug 'updated' already exists"))
                .andExpect(jsonPath("$.code").value("ORGANIZATION_ALREADY_EXISTS"))
                .andExpect(jsonPath("$", aMapWithSize(4)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":null,\"slug\":null}", "{\"name\":\"  \",\"slug\":\"  \"}"})
    void updateRejectsMissingNullAndBlankFields(String body) throws Exception {
        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.slug").exists());
        verifyNoInteractions(service);
    }

    @Test
    void updateRejectsFieldsExceedingDatabaseLimits() throws Exception {
        String body = "{\"name\":\"" + "n".repeat(256) + "\",\"slug\":\"" + "s".repeat(101) + "\"}";
        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.slug").exists());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "{\"name\":{},\"slug\":\"valid\"}"})
    void updateRejectsMissingMalformedAndWrongTypeBody(String body) throws Exception {
        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"))
                .andExpect(jsonPath("$.message").value("Request body is missing or contains invalid JSON"));
        verifyNoInteractions(service);
    }

    @Test
    void updateAndDeleteRejectInvalidUuid() throws Exception {
        mvc.perform(put("/api/organizations/not-a-uuid")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.message").value("Parameter 'id' must be a valid UUID"));
        mvc.perform(delete("/api/organizations/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.message").value("Parameter 'id' must be a valid UUID"));
        verifyNoInteractions(service);
    }

    @Test
    void databaseConflictDoesNotExposeInternalDetails() throws Exception {
        when(service.update(ID, "Updated", "updated"))
                .thenThrow(new DataIntegrityViolationException("private SQL details"));
        doThrow(new DataIntegrityViolationException("private SQL details")).when(service).delete(ID);

        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DATA_INTEGRITY_VIOLATION"))
                .andExpect(jsonPath("$.message").value("Operation conflicts with existing data or related records"));
        mvc.perform(delete(URL)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DATA_INTEGRITY_VIOLATION"))
                .andExpect(jsonPath("$.message").value("Operation conflicts with existing data or related records"));
    }

    @Test
    void concurrentDeletionReturnsConflict() throws Exception {
        doThrow(new OptimisticLockingFailureException("stale row")).when(service).delete(ID);

        mvc.perform(delete(URL)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"))
                .andExpect(jsonPath("$.message").value("Record was changed or deleted by another request"));
    }
    @Test
    void createAndFindByIdUseMapper() throws Exception {
        Organization organization = organization(ID, "Updated", "updated");
        var authentication = org.springframework.security.authentication.UsernamePasswordAuthenticationToken
                .authenticated(UUID.randomUUID().toString(), null, List.of());
        when(service.create("Updated", "updated", authentication)).thenReturn(organization);
        when(service.findById(ID)).thenReturn(organization);

        mvc.perform(post("/api/organizations").principal(authentication).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.name").value("Updated"))
                .andExpect(jsonPath("$.slug").value("updated"))
                .andExpect(jsonPath("$.createdAt").value("2026-01-01T00:00:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-01-02T00:00:00Z"));
        mvc.perform(get(URL)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.name").value("Updated"))
                .andExpect(jsonPath("$.slug").value("updated"))
                .andExpect(jsonPath("$.createdAt").value("2026-01-01T00:00:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-01-02T00:00:00Z"));
    }

    @Test
    void findAllMapsListInOrderAndSupportsEmptyList() throws Exception {
        UUID secondId = UUID.randomUUID();
        List<Organization> organizations = List.of(
                organization(ID, "First", "first"), organization(secondId, "Second", "second"));
        when(service.findAll())
                .thenReturn(organizations)
                .thenReturn(List.of());

        mvc.perform(get("/api/organizations")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(ID.toString()))
                .andExpect(jsonPath("$[0].name").value("First"))
                .andExpect(jsonPath("$[0].slug").value("first"))
                .andExpect(jsonPath("$[0].createdAt").value("2026-01-01T00:00:00Z"))
                .andExpect(jsonPath("$[0].updatedAt").value("2026-01-02T00:00:00Z"))
                .andExpect(jsonPath("$[1].id").value(secondId.toString()))
                .andExpect(jsonPath("$[1].name").value("Second"))
                .andExpect(jsonPath("$[1].slug").value("second"));
        mvc.perform(get("/api/organizations")).andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createRetainsValidationWithSeparateRequestDto() throws Exception {
        mvc.perform(post("/api/organizations").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.slug").exists());
        verifyNoInteractions(service);
    }

    @Test
    void frameworkErrorsUseApiErrorAndPreserveHttpSemantics() throws Exception {
        mvc.perform(patch(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(header().string("Allow", containsString("PUT")));
        mvc.perform(put(URL).contentType(MediaType.TEXT_PLAIN).content(BODY))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        verifyNoInteractions(service);
    }

    @Test
    void unexpectedErrorUsesContractWithoutExposingInternalDetails() throws Exception {
        when(service.findById(ID)).thenThrow(new IllegalStateException("private database details"));

        mvc.perform(get(URL)).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(jsonPath("$", aMapWithSize(4)));
    }

    private Organization organization(UUID id, String name, String slug) {
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(id);
        when(organization.getName()).thenReturn(name);
        when(organization.getSlug()).thenReturn(slug);
        when(organization.getCreatedAt()).thenReturn(Instant.parse("2026-01-01T00:00:00Z"));
        when(organization.getUpdatedAt()).thenReturn(Instant.parse("2026-01-02T00:00:00Z"));
        return organization;
    }
}
