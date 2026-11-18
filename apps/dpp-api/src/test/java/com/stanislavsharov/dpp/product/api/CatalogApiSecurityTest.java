package com.stanislavsharov.dpp.product.api;

import com.stanislavsharov.dpp.common.api.GlobalExceptionHandler;
import com.stanislavsharov.dpp.common.security.SecurityConfig;
import com.stanislavsharov.dpp.systemuserroles.persistence.SystemUserRoleRepository;
import com.stanislavsharov.dpp.membership.domain.*;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.product.application.*;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.product_category.api.*;
import com.stanislavsharov.dpp.product_category.application.*;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.Instant;
import java.util.*;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real HTTP mappings, validation, mappers, security filter chain and method security.
 * JWT signature decoding and repositories are mocked; no database or migration is used. */
@SpringJUnitWebConfig(CatalogApiSecurityTest.Config.class)
class CatalogApiSecurityTest {
    private static final String PRODUCTS = "/api/products";
    private static final String CATEGORIES = "/api/productscategory";
    private final UUID userId = UUID.randomUUID();
    private final UUID organizationId = UUID.randomUUID();
    private final UUID categoryId = UUID.randomUUID();
    private final UUID productId = UUID.randomUUID();
    @Autowired WebApplicationContext context;
    @Autowired FilterChainProxy filter;
    @Autowired JwtDecoder decoder;
    @Autowired ProductRepository products;
    @Autowired ProductCategoryRepository categories;
    @Autowired OrganizationRepository organizations;
    @Autowired MembershipRepository memberships;
    private MockMvc mvc;
    private Product product;
    private ProductCategory category;

    @BeforeEach
    void setUp() {
        reset(decoder, products, categories, organizations, memberships);
        when(decoder.decode("valid")).thenReturn(jwt("read"));
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(filter).build();
        Organization organization = new Organization("Org", "org");
        ReflectionTestUtils.setField(organization, "id", organizationId);
        category = new ProductCategory("CODE", "Category");
        ReflectionTestUtils.setField(category, "id", categoryId);
        ReflectionTestUtils.setField(category, "createdAt", Instant.parse("2026-01-01T00:00:00Z"));
        product = new Product(organization, category, "SKU", "Product", "Description");
        ReflectionTestUtils.setField(product, "id", productId);
        ReflectionTestUtils.setField(product, "createdAt", Instant.parse("2026-01-01T00:00:00Z"));
        ReflectionTestUtils.setField(product, "updatedAt", Instant.parse("2026-01-02T00:00:00Z"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "POST", "PUT", "DELETE"})
    void endpointsRejectMissingBearerToken(String method) throws Exception {
        for (String base : List.of(PRODUCTS, CATEGORIES)) {
            String path = method.equals("PUT") || method.equals("DELETE") ? base + "/" + productId : base;
            mvc.perform(request(org.springframework.http.HttpMethod.valueOf(method), path))
                    .andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(products, categories, organizations, memberships);
    }

    @Test
    void invalidBearerTokenIs401() throws Exception {
        when(decoder.decode("invalid")).thenThrow(new BadJwtException("invalid signature"));
        mvc.perform(get(PRODUCTS).header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(products, memberships);
    }

    @ParameterizedTest
    @EnumSource(MembershipRole.class)
    void everyMemberRoleReadsOnlyItsOrganization(MembershipRole role) throws Exception {
        allow(role);
        when(products.findByOrganization_IdAndId(organizationId, productId)).thenReturn(Optional.of(product));
        when(products.findAllByOrganization_Id(organizationId)).thenReturn(List.of(product));
        perform(get(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(productId.toString()))
                .andExpect(jsonPath("$.organizationId").value(organizationId.toString()))
                .andExpect(jsonPath("$.categoryId").value(categoryId.toString()))
                .andExpect(jsonPath("$.identifier").value("SKU"))
                .andExpect(jsonPath("$.description").value("Description"))
                .andExpect(jsonPath("$.createdAt").value("2026-01-01T00:00:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-01-02T00:00:00Z"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.organization").doesNotExist());
        perform(get(PRODUCTS).param("organizationId", organizationId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(productId.toString()));
        perform(get(PRODUCTS).param("organizationId", UUID.randomUUID().toString()))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @EnumSource(MembershipRole.class)
    void productWriteEndpointsEnforceRoleMatrix(MembershipRole role) throws Exception {
        allow(role);
        when(organizations.findById(organizationId)).thenReturn(Optional.of(product.getOrganization()));
        when(categories.findById(categoryId)).thenReturn(Optional.of(category));
        when(products.save(any())).thenReturn(product);
        when(products.findByOrganization_IdAndId(organizationId, productId)).thenReturn(Optional.of(product));
        boolean canEdit = role != MembershipRole.VIEWER;
        perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(createBody()))
                .andExpect(status().is(canEdit ? 201 : 403));
        perform(put(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Updated\",\"description\":null}"))
                .andExpect(status().is(canEdit ? 200 : 403));
        boolean canDelete = role == MembershipRole.OWNER || role == MembershipRole.ADMIN;
        perform(delete(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString()))
                .andExpect(status().is(canDelete ? 204 : 403));
        if (!canEdit) verifyNoInteractions(products, categories, organizations);
        if (!canDelete) verify(products, never()).delete(any());
    }

    @Test
    void nonMemberCannotReadOrMutateProducts() throws Exception {
        perform(get(PRODUCTS).param("organizationId", organizationId.toString())).andExpect(status().isForbidden());
        perform(get(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString())).andExpect(status().isForbidden());
        perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(createBody())).andExpect(status().isForbidden());
        perform(put(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Updated\"}")).andExpect(status().isForbidden());
        perform(delete(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString())).andExpect(status().isForbidden());
        verifyNoInteractions(products, categories, organizations);
    }

    @Test
    void foreignProductIdDoesNotBypassOrganizationScope() throws Exception {
        allow(MembershipRole.OWNER);
        perform(get(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString())).andExpect(status().isNotFound());
        perform(put(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Updated\"}")).andExpect(status().isNotFound());
        perform(delete(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString())).andExpect(status().isNotFound());
        verify(products, times(3)).findByOrganization_IdAndId(organizationId, productId);
        verify(products, never()).delete(any());
    }

    @Test
    void productEmptyListAndDeleteResponse() throws Exception {
        allow(MembershipRole.OWNER);
        when(products.findAllByOrganization_Id(organizationId)).thenReturn(List.of());
        perform(get(PRODUCTS).param("organizationId", organizationId.toString())).andExpect(status().isOk()).andExpect(content().json("[]"));
        when(products.findByOrganization_IdAndId(organizationId, productId)).thenReturn(Optional.of(product));
        perform(delete(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString()))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{", "{\"name\":\" \"}", "{\"name\":null}"})
    void productInvalidBodiesAre400BeforeService(String body) throws Exception {
        perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        perform(put(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        verifyNoInteractions(products, memberships, organizations, categories);
    }

    @Test
    void oversizedProductFieldsAreRejected() throws Exception {
        perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON)
                .content(createBody().replace("SKU", "s".repeat(101)).replace("Product", "n".repeat(256))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.identifier").exists())
                .andExpect(jsonPath("$.errors.name").exists());
        verifyNoInteractions(products, memberships);
    }

    @Test
    void invalidUuidMissingQueryAndUnsupportedMediaAreRejected() throws Exception {
        perform(get(PRODUCTS)).andExpect(status().isBadRequest());
        perform(get(PRODUCTS).param("organizationId", "bad")).andExpect(status().isBadRequest());
        perform(get(PRODUCTS + "/bad").param("organizationId", organizationId.toString())).andExpect(status().isBadRequest());
        perform(post(PRODUCTS).contentType(MediaType.TEXT_PLAIN).content("x")).andExpect(status().isUnsupportedMediaType());
        perform(get(CATEGORIES + "/bad")).andExpect(status().isBadRequest());
        verifyNoInteractions(products, memberships, categories);
    }

    @Test
    void databaseAndOptimisticConflictsDoNotExposeSql() throws Exception {
        allow(MembershipRole.OWNER);
        when(products.findByOrganization_IdAndId(organizationId, productId)).thenReturn(Optional.of(product));
        doThrow(new DataIntegrityViolationException("private SQL")).when(products).delete(product);
        perform(delete(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DATA_INTEGRITY_VIOLATION"));
        doThrow(new OptimisticLockingFailureException("private SQL")).when(products).flush();
        perform(put(PRODUCTS + "/" + productId).param("organizationId", organizationId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Updated\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));
    }

    @Test
    void categoriesAreSharedAndMapAllResponseFields() throws Exception {
        when(categories.findById(categoryId)).thenReturn(Optional.of(category));
        when(categories.findAll()).thenReturn(List.of(category)).thenReturn(List.of());
        perform(get(CATEGORIES + "/" + categoryId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(categoryId.toString()))
                .andExpect(jsonPath("$.code").value("CODE"))
                .andExpect(jsonPath("$.name").value("Category"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.createdAt").value("2026-01-01T00:00:00Z"));
        perform(get(CATEGORIES)).andExpect(status().isOk()).andExpect(jsonPath("$[0].code").value("CODE"));
        perform(get(CATEGORIES)).andExpect(status().isOk()).andExpect(content().json("[]"));
        verifyNoInteractions(memberships);
    }

    @Test
    void missingCategoryIs404() throws Exception {
        perform(get(CATEGORIES + "/" + categoryId)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"read", "ROLE_ADMIN", "ADMIN"})
    void currentJwtConverterDoesNotGrantGlobalAdminFromScope(String scope) throws Exception {
        // JWT scopes cannot replace a SYSTEM_ADMIN role stored in the database.
        when(decoder.decode("valid")).thenReturn(jwt(scope));
        perform(post(CATEGORIES).contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"CODE\",\"name\":\"Name\"}"))
                .andExpect(status().isForbidden());
        perform(put(CATEGORIES + "/" + categoryId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Name\",\"active\":false}"))
                .andExpect(status().isForbidden());
        perform(delete(CATEGORIES + "/" + categoryId)).andExpect(status().isForbidden());
        verifyNoInteractions(categories);
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer valid"));
    }

    private Jwt jwt(String scope) {
        return Jwt.withTokenValue("valid").header("alg", "RS256").subject(userId.toString())
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(900)).claim("scope", scope).build();
    }

    private String createBody() {
        return "{\"organizationId\":\"" + organizationId + "\",\"categoryId\":\"" + categoryId
                + "\",\"identifier\":\"SKU\",\"name\":\"Product\",\"description\":\"Description\"}";
    }

    private void allow(MembershipRole role) {
        Membership membership = mock(Membership.class);
        when(membership.getRole()).thenReturn(role);
        when(memberships.findByUser_IdAndOrganization_Id(userId, organizationId)).thenReturn(Optional.of(membership));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfig.class, GlobalExceptionHandler.class, ProductController.class, ProductMapper.class,
            ProductService.class, ProductAuthorizationService.class, ProductCategoryController.class,
            ProductCategoryMapper.class, ProductCategoryService.class, ProductCategoryAuthorizationService.class})
    static class Config {
        @Bean SystemUserRoleRepository systemRoles() { return mock(SystemUserRoleRepository.class); }
        @Bean JwtDecoder decoder() { return mock(JwtDecoder.class); }
        @Bean ProductRepository products() { return mock(ProductRepository.class); }
        @Bean ProductCategoryRepository categories() { return mock(ProductCategoryRepository.class); }
        @Bean OrganizationRepository organizations() { return mock(OrganizationRepository.class); }
        @Bean MembershipRepository memberships() { return mock(MembershipRepository.class); }
    }
}
