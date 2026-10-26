package com.stanislavsharov.dpp.product_category.api;

import com.stanislavsharov.dpp.common.api.GlobalExceptionHandler;
import com.stanislavsharov.dpp.product_category.application.ProductCategoryService;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** HTTP contract tests; security is covered separately by CatalogApiSecurityTest and service proxy tests. */
class ProductCategoryControllerTest {
    private static final String URL = "/api/productscategory";
    private final UUID id = UUID.randomUUID();
    private final ProductCategoryService service = mock(ProductCategoryService.class);
    private LocalValidatorFactoryBean validator;
    private MockMvc mvc;
    private ProductCategory category;

    @BeforeEach
    void setUp() {
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new ProductCategoryController(service, new ProductCategoryMapper()))
                .setValidator(validator).setControllerAdvice(new GlobalExceptionHandler()).build();
        category = new ProductCategory("CODE", "Name");
        ReflectionTestUtils.setField(category, "id", id);
        ReflectionTestUtils.setField(category, "createdAt", Instant.parse("2026-01-01T00:00:00Z"));
    }

    @AfterEach
    void tearDown() { validator.close(); }

    @Test
    void createReturnsFullDtoAnd201() throws Exception {
        when(service.createCategory("CODE", "Name")).thenReturn(category);
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"CODE\",\"name\":\"Name\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.code").value("CODE")).andExpect(jsonPath("$.name").value("Name"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.createdAt").value("2026-01-01T00:00:00Z"));
        verify(service).createCategory("CODE", "Name");
    }

    @Test
    void updatePassesFalseActiveAndReturnsDto() throws Exception {
        category.updateDetails("Name", false);
        when(service.updateCategory(id, "Name", false)).thenReturn(category);
        mvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content(body(false)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.code").value("CODE"));
        verify(service).updateCategory(id, "Name", false);
    }

    @Test
    void deleteReturns204WithoutBody() throws Exception {
        mvc.perform(delete(URL + "/" + id)).andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(service).deleteCategory(id);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"code\":null,\"name\":null}", "{\"code\":\" \",\"name\":\" \"}"})
    void missingNullOrBlankRequiredFieldsAre400(String body) throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        mvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"code\":\"CODE\",\"name\":\"Name\"}",
            "{\"code\":\"CODE\",\"name\":\"Name\",\"active\":null}"})
    void updateRequiresExplicitActive(String body) throws Exception {
        mvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.active").exists());
        verifyNoInteractions(service);
    }

    @Test
    void oversizedFieldsAre400() throws Exception {
        String invalid = "{\"code\":\"" + "c".repeat(51) + "\",\"name\":\"" + "n".repeat(101) + "\",\"active\":true}";
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.code").exists())
                .andExpect(jsonPath("$.errors.name").exists());
        mvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void malformedJsonAndUuidAre400() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"));
        mvc.perform(delete(URL + "/bad")).andExpect(status().isBadRequest());
        mvc.perform(put(URL + "/bad").contentType(MediaType.APPLICATION_JSON).content(body(true)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void serviceNotFoundAndConflictUseErrorContract() throws Exception {
        when(service.getCategoryById(id)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
        when(service.createCategory("CODE", "Name")).thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Category code already exists"));
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Category is used by products")).when(service).deleteCategory(id);
        mvc.perform(get(URL + "/" + id)).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"CODE\",\"name\":\"Name\"}")).andExpect(status().isConflict());
        mvc.perform(delete(URL + "/" + id)).andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
    }

    private String body(boolean active) {
        return "{\"name\":\"Name\",\"active\":" + active + "}";
    }
}
