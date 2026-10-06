package com.stanislavsharov.dpp.organization;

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

import static org.hamcrest.Matchers.containsString;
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
        mvc = MockMvcBuilders.standaloneSetup(new OrganizationController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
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
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists());
    }

    @Test
    void deleteReturnsNoContentThenNotFoundOnRepeatedRequest() throws Exception {
        doNothing().doThrow(new OrganizationNotFoundException(ID)).when(service).delete(ID);

        mvc.perform(delete(URL)).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(delete(URL)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Organization not found: " + ID));
        verify(service, times(2)).delete(ID);
    }

    @Test
    void updateMissingOrganizationReturnsNotFound() throws Exception {
        when(service.update(ID, "Updated", "updated")).thenThrow(new OrganizationNotFoundException(ID));

        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Organization not found: " + ID));
    }

    @Test
    void updateDuplicateSlugReturnsConflict() throws Exception {
        when(service.update(ID, "Updated", "updated"))
                .thenThrow(new OrganizationAlreadyExistsException("updated"));

        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("updated")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":null,\"slug\":null}", "{\"name\":\"  \",\"slug\":\"  \"}"})
    void updateRejectsMissingNullAndBlankFields(String body) throws Exception {
        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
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
                .andExpect(jsonPath("$.message").value("Request body is missing or contains invalid JSON"));
        verifyNoInteractions(service);
    }

    @Test
    void updateAndDeleteRejectInvalidUuid() throws Exception {
        mvc.perform(put("/api/organizations/not-a-uuid")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parameter 'id' must be a valid UUID"));
        mvc.perform(delete("/api/organizations/not-a-uuid"))
                .andExpect(status().isBadRequest())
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
                .andExpect(jsonPath("$.message").value("Operation conflicts with existing data or related records"));
        mvc.perform(delete(URL)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Operation conflicts with existing data or related records"));
    }

    @Test
    void concurrentDeletionReturnsConflict() throws Exception {
        doThrow(new OptimisticLockingFailureException("stale row")).when(service).delete(ID);

        mvc.perform(delete(URL)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Record was changed or deleted by another request"));
    }
}
