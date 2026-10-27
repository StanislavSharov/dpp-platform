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
import com.stanislavsharov.dpp.common.audit.*;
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
import com.stanislavsharov.dpp.common.domain.BusinessException;
import com.stanislavsharov.dpp.common.domain.DomainValidationException;
import org.mockito.ArgumentCaptor;
import java.util.*;
import java.time.LocalDate;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProductItemCrudTest {
    private final ProductItemRepository repository = mock(ProductItemRepository.class);
    private final ProductBatchRepository parents = mock(ProductBatchRepository.class);
    private final NumberCorrectionAuditRepository auditRepository = mock(NumberCorrectionAuditRepository.class);
    private final MembershipRepository memberships = mock(MembershipRepository.class);
    private final UUID userId = UUID.randomUUID(), orgId = UUID.randomUUID(), productId = UUID.randomUUID(), batchId = UUID.randomUUID(), id = UUID.randomUUID();
    private final Product product = new Product(new Organization("Org", "org"), new ProductCategory("CODE", "Category"), "SKU", "Product", null);
    private final ProductBatch batch = new ProductBatch(product, "BATCH", null);
    private final ProductItem entity = new ProductItem(batch, "SERIAL");
    private AnnotationConfigApplicationContext context;
    private ProductItemService service;
    private MockMvc mvc;
    private static final String URL = "/api/product-items";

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
        context.registerBean(ProductItemService.class, () -> new ProductItemService(repository, parents, auditRepository));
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
    void rolesProtectCreateReadDeleteAndCorrection(MembershipRole role) {
        allow(role);
        existing();
        when(repository.saveAndFlush(any())).thenReturn(entity);
        assertSame(entity, service.findById(orgId, id));
        if (role == MembershipRole.VIEWER) {
            assertThrows(AccessDeniedException.class, () -> service.create(orgId, batchId, "SERIAL"));
        } else {
            assertSame(entity, service.create(orgId, batchId, "SERIAL"));
        }
        if (role == MembershipRole.OWNER || role == MembershipRole.ADMIN) {
            service.correctNumber(orgId, id, "CORRECTED", "Typing error", 0L);
            assertEquals("CORRECTED", entity.getSerialNumber());
            service.delete(orgId, id);
            verify(repository).delete(entity);
        } else {
            assertThrows(AccessDeniedException.class, () -> service.correctNumber(orgId, id, "CORRECTED", "Typing error", 0L));
            assertThrows(AccessDeniedException.class, () -> service.delete(orgId, id));
            verifyNoInteractions(auditRepository);
        }
    }

    @Test
    void correctionRecordsTrustedActorOldAndNewValues() {
        allow(MembershipRole.OWNER);
        existing();
        service.correctNumber(orgId, id, "CORRECTED", "Typing error", 0L);
        var capture = ArgumentCaptor.forClass(NumberCorrectionAudit.class);
        verify(auditRepository).save(capture.capture());
        var audit = capture.getValue();
        assertEquals(userId, audit.getActorUserId());
        assertEquals(orgId, audit.getOrganizationId());
        assertEquals(productId, audit.getProductId());
        assertEquals(id, audit.getTargetId());
        assertEquals("SERIAL", audit.getOldNumber());
        assertEquals("CORRECTED", audit.getNewNumber());
        assertEquals("Typing error", audit.getReason());
        assertEquals(0, audit.getPreviousVersion());
        assertNotNull(audit.getCorrectedAt());
        verify(repository).flush();
    }

    @Test
    void staleDuplicateNoopAndInvalidReasonDoNotChangeNumberOrAudit() {
        allow(MembershipRole.OWNER);
        existing();
        assertStatus(409, () -> service.correctNumber(orgId, id, "CORRECTED", "Reason", 1L));
        assertThrows(DomainValidationException.class, () -> service.correctNumber(orgId, id, "CORRECTED", " ", 0L));
        assertThrows(DomainValidationException.class, () -> service.correctNumber(orgId, id, "CORRECTED", "Reason", null));
        assertThrows(BusinessException.class, () -> service.correctNumber(orgId, id, "SERIAL", "Reason", 0L));
        when(repository.existsByProduct_IdAndSerialNumberAndIdNot(productId, "DUPLICATE", id)).thenReturn(true);
        assertStatus(409, () -> service.correctNumber(orgId, id, "DUPLICATE", "Reason", 0L));
        assertEquals("SERIAL", entity.getSerialNumber());
        verifyNoInteractions(auditRepository);
        verify(repository, never()).flush();
    }

    @Test
    void auditFailurePreventsMutation() {
        allow(MembershipRole.OWNER);
        existing();
        when(auditRepository.save(any())).thenThrow(new IllegalStateException("Audit unavailable"));
        assertThrows(IllegalStateException.class, () -> service.correctNumber(orgId, id, "CORRECTED", "Reason", 0L));
        assertEquals("SERIAL", entity.getSerialNumber());
        verify(repository, never()).flush();
    }

    @Test
    void foreignOrganizationCannotAccessCorrections() {
        allow(MembershipRole.OWNER);
        assertThrows(AccessDeniedException.class, () -> service.correctNumber(UUID.randomUUID(), id, "NEW", "Reason", 0L));
        assertStatus(404, () -> service.correctNumber(orgId, UUID.randomUUID(), "NEW", "Reason", 0L));
        verifyNoInteractions(auditRepository);
    }

    @Test
    void nonMemberCannotAccessOperations() {
        assertThrows(AccessDeniedException.class, () -> service.create(orgId, batchId, "SERIAL"));
        assertThrows(AccessDeniedException.class, () -> service.findAll(orgId, batchId));
        assertThrows(AccessDeniedException.class, () -> service.findById(orgId, id));
        assertThrows(AccessDeniedException.class, () -> service.correctNumber(orgId, id, "NEW", "Reason", 0L));
        assertThrows(AccessDeniedException.class, () -> service.delete(orgId, id));
        verifyNoInteractions(repository, parents, auditRepository);
    }

    @Test
    void correctionHttpRequiresReasonAndVersion() throws Exception {
        allow(MembershipRole.OWNER);
        existing();
        mvc.perform(post(URL + "/" + id + "/number-corrections").param("organizationId", orgId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"newNumber\":\"NEW\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(auditRepository);
        mvc.perform(post(URL + "/" + id + "/number-corrections").param("organizationId", orgId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"newNumber\":\"NEW\",\"reason\":\"Typo\",\"expectedVersion\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.serialNumber").value("NEW"));
    }

    @Test
    void ordinaryItemPutNoLongerExists() throws Exception {
        allow(MembershipRole.OWNER);
        mvc.perform(put(URL + "/" + id).param("organizationId", orgId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"serialNumber\":\"CHANGED\"}"))
                .andExpect(status().isMethodNotAllowed());
        verifyNoInteractions(repository, auditRepository);
    }

    @Test
    void missingParentAndInvalidCreateCannotPersist() {
        allow(MembershipRole.OWNER);
        assertStatus(404, () -> service.create(orgId, batchId, "SERIAL"));
        assertStatus(404, () -> service.findAll(orgId, batchId));
        assertThrows(InvalidParameterException.class, () -> service.create(orgId, batchId, " "));
        assertThrows(InvalidParameterException.class, () -> service.create(orgId, null, "SERIAL"));
        verifyNoInteractions(repository, auditRepository);
    }

    @Test
    void duplicateCreateStillConflicts() {
        allow(MembershipRole.OWNER);
        existing();
        when(repository.existsByProduct_IdAndSerialNumber(productId, "SERIAL")).thenReturn(true);
        assertStatus(409, () -> service.create(orgId, batchId, "SERIAL"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void listingAndReadingStillMapDtos() throws Exception {
        allow(MembershipRole.VIEWER);
        existing();
        when(repository.findAllByProduct_Organization_IdAndBatch_Id(orgId, batchId)).thenReturn(List.of(entity)).thenReturn(List.of());
        mvc.perform(get(URL + "/" + id).param("organizationId", orgId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.serialNumber").value("SERIAL"));
        mvc.perform(get(URL).param("organizationId", orgId.toString()).param("batchId", batchId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id.toString()));
        mvc.perform(get(URL).param("organizationId", orgId.toString()).param("batchId", batchId.toString()))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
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
        assertEquals(expected, assertThrows(BusinessException.class, operation).getError().getStatus());
    }
}
