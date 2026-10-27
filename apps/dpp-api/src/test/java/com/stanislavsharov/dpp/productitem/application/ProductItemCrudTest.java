package com.stanislavsharov.dpp.productitem.application;

import com.stanislavsharov.dpp.productitem.api.*;
import com.stanislavsharov.dpp.productitem.domain.ProductItem;
import com.stanislavsharov.dpp.productitem.persistance.ProductItemRepository;
import com.stanislavsharov.dpp.productbatch.persistence.ProductBatchRepository;
import com.stanislavsharov.dpp.product.application.ProductAuthorizationService;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.membership.domain.*;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import com.stanislavsharov.dpp.common.api.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProductItemCrudTest {
    private final ProductItemRepository repository = mock(ProductItemRepository.class);
    private final ProductBatchRepository parents = mock(ProductBatchRepository.class);
    private final MembershipRepository memberships = mock(MembershipRepository.class);
    private final UUID userId = UUID.randomUUID(), orgId = UUID.randomUUID(), productId = UUID.randomUUID(), batchId = UUID.randomUUID(), id = UUID.randomUUID();
    private final Product product = new Product(new Organization("Org", "org"), new ProductCategory("CODE", "Category"), "SKU", "Product", null);
    private final ProductBatch batch = new ProductBatch(product, "BATCH", null);
    private final ProductItem entity = new ProductItem(batch, "SERIAL");
    private AnnotationConfigApplicationContext context;
    private ProductItemService service;
    private MockMvc mvc;
    private static final String URL = "/api/product-items";
    private static final String BODY = "{\"serialNumber\":\"SERIAL\"}";

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class Config {}

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(product, "id", productId);
        ReflectionTestUtils.setField(batch, "id", batchId);
        ReflectionTestUtils.setField(entity, "id", id);
        context = new AnnotationConfigApplicationContext();
        context.register(Config.class);
        context.registerBean("productItemAuth", ProductItemAuthorizationService.class,
                () -> new ProductItemAuthorizationService(new ProductAuthorizationService(memberships)));
        context.registerBean(ProductItemService.class, () -> new ProductItemService(repository, parents));
        context.refresh();
        service = context.getBean(ProductItemService.class);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of()));
        mvc = MockMvcBuilders.standaloneSetup(new ProductItemController(service, new ProductItemMapper()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @AfterEach
    void tearDown() { SecurityContextHolder.clearContext(); context.close(); }

    @ParameterizedTest
    @EnumSource(MembershipRole.class)
    void roleMatrixProtectsEveryOperation(MembershipRole role) {
        allow(role);
        existing();
        when(repository.saveAndFlush(any())).thenReturn(entity);
        when(repository.findAllByProduct_Organization_IdAndBatch_Id(orgId, batchId)).thenReturn(List.of(entity));
        assertSame(entity, service.findById(orgId, id));
        assertEquals(List.of(entity), service.findAll(orgId, batchId));
        if (role == MembershipRole.VIEWER) {
            assertThrows(AccessDeniedException.class, () -> service.create(orgId, batchId, "SERIAL"));
            assertThrows(AccessDeniedException.class, () -> service.update(orgId, id, "NEW-SERIAL"));
            verify(repository, never()).saveAndFlush(any());
            verify(repository, never()).flush();
        } else {
            assertSame(entity, service.create(orgId, batchId, "SERIAL"));
            assertSame(entity, service.update(orgId, id, "NEW-SERIAL"));
            assertSame(product, entity.getProduct());
        }
        if (role == MembershipRole.OWNER || role == MembershipRole.ADMIN) {
            service.delete(orgId, id);
            verify(repository).delete(entity);
        } else {
            assertThrows(AccessDeniedException.class, () -> service.delete(orgId, id));
            verify(repository, never()).delete(any());
        }
    }

    @Test
    void nonMemberCannotAccessAnyOperation() {
        assertThrows(AccessDeniedException.class, () -> service.create(orgId, batchId, "SERIAL"));
        assertThrows(AccessDeniedException.class, () -> service.findAll(orgId, batchId));
        assertThrows(AccessDeniedException.class, () -> service.findById(orgId, id));
        assertThrows(AccessDeniedException.class, () -> service.update(orgId, id, "NEW-SERIAL"));
        assertThrows(AccessDeniedException.class, () -> service.delete(orgId, id));
        verifyNoInteractions(repository, parents);
    }

    @Test
    void membershipInOtherOrganizationDoesNotGrantAccess() {
        allow(MembershipRole.OWNER);
        UUID foreign = UUID.randomUUID();
        assertThrows(AccessDeniedException.class, () -> service.findById(foreign, id));
        assertThrows(AccessDeniedException.class, () -> service.update(foreign, id, "NEW-SERIAL"));
        verifyNoInteractions(repository, parents);
    }

    @Test
    void missingOrForeignParentIs404() {
        allow(MembershipRole.OWNER);
        assertStatus(404, () -> service.create(orgId, batchId, "SERIAL"));
        assertStatus(404, () -> service.findAll(orgId, batchId));
        verifyNoInteractions(repository);
    }

    @Test
    void missingOrForeignRecordIs404() {
        allow(MembershipRole.OWNER);
        assertStatus(404, () -> service.findById(orgId, id));
        assertStatus(404, () -> service.update(orgId, id, "NEW-SERIAL"));
        assertStatus(404, () -> service.delete(orgId, id));
        verify(repository, never()).flush();
        verify(repository, never()).delete(any());
    }

    @Test
    void duplicateCreateIs409() {
        allow(MembershipRole.OWNER);
        existing();
        when(repository.existsByProduct_IdAndSerialNumber(productId, "SERIAL")).thenReturn(true);
        assertStatus(409, () -> service.create(orgId, batchId, "SERIAL"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void invalidDetailsAndIdsFailBeforePersistence() {
        allow(MembershipRole.OWNER);
        assertThrows(InvalidParameterException.class, () -> service.create(orgId, batchId, " "));
        assertThrows(InvalidParameterException.class, () -> service.update(orgId, id, " "));
        assertThrows(InvalidParameterException.class, () -> service.findById(orgId, new UUID(0, 0)));
        assertThrows(InvalidParameterException.class, () -> service.create(orgId, null, "SERIAL"));
        verifyNoInteractions(repository, parents);
    }

    @Test
    void httpCrudUsesDtosAndExpectedStatuses() throws Exception {
        allow(MembershipRole.OWNER);
        existing();
        when(repository.saveAndFlush(any())).thenReturn(entity);
        when(repository.findAllByProduct_Organization_IdAndBatch_Id(orgId, batchId)).thenReturn(List.of(entity)).thenReturn(List.of());
        String createBody = "{\"organizationId\":\"" + orgId + "\",\"batchId\":\"" + batchId + "\"," + BODY.substring(1);
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(createBody))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.productId").value(productId.toString()));
        mvc.perform(get(URL + "/" + id).param("organizationId", orgId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(0));
        mvc.perform(get(URL).param("organizationId", orgId.toString()).param("batchId", batchId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id.toString()));
        mvc.perform(get(URL).param("organizationId", orgId.toString()).param("batchId", batchId.toString()))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(put(URL + "/" + id).param("organizationId", orgId.toString()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
        mvc.perform(delete(URL + "/" + id).param("organizationId", orgId.toString()))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
    }

    @Test
    void httpValidationAndForbiddenResponses() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(URL + "/bad").param("organizationId", orgId.toString())).andExpect(status().isBadRequest());
        mvc.perform(get(URL + "/" + id).param("organizationId", orgId.toString())).andExpect(status().isForbidden());
        verifyNoInteractions(repository, parents);
    }

    @Test
    void databaseConflictIs409WithoutSqlLeak() throws Exception {
        allow(MembershipRole.OWNER);
        existing();
        doThrow(new org.springframework.dao.DataIntegrityViolationException("private SQL")).when(repository).flush();
        mvc.perform(delete(URL + "/" + id).param("organizationId", orgId.toString()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DATA_INTEGRITY_VIOLATION"));
    }

    @Test
    void updateRejectsNumberUsedElsewhereInProduct() {
        allow(MembershipRole.OWNER);
        existing();
        when(repository.existsByProduct_IdAndSerialNumberAndIdNot(productId, "NEW-SERIAL", id)).thenReturn(true);
        assertStatus(409, () -> service.update(orgId, id, "NEW-SERIAL"));
        verify(repository, never()).flush();
    }

    private void existing() {
        when(parents.findByProduct_Organization_IdAndId(orgId, batchId)).thenReturn(Optional.of(batch));
        when(repository.findByProduct_Organization_IdAndId(orgId, id)).thenReturn(Optional.of(entity));
    }
    private void allow(MembershipRole role) {
        Membership member = mock(Membership.class);
        when(member.getRole()).thenReturn(role);
        when(memberships.findByUser_IdAndOrganization_Id(userId, orgId)).thenReturn(Optional.of(member));
    }
    private void assertStatus(int expected, org.junit.jupiter.api.function.Executable operation) {
        assertEquals(expected, assertThrows(ResponseStatusException.class, operation).getStatusCode().value());
    }
}
