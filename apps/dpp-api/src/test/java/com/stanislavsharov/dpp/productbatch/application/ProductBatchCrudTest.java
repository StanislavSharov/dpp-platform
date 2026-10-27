package com.stanislavsharov.dpp.productbatch.application;

import com.stanislavsharov.dpp.productbatch.api.*;
import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import com.stanislavsharov.dpp.productbatch.persistence.ProductBatchRepository;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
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

class ProductBatchCrudTest {
    private final ProductBatchRepository repository = mock(ProductBatchRepository.class);
    private final ProductRepository parents = mock(ProductRepository.class);
    private final NumberCorrectionAuditRepository auditRepository = mock(NumberCorrectionAuditRepository.class);
    private final MembershipRepository memberships = mock(MembershipRepository.class);
    private final UUID userId = UUID.randomUUID(), orgId = UUID.randomUUID(), productId = UUID.randomUUID(), batchId = UUID.randomUUID(), id = UUID.randomUUID();
    private final Product product = new Product(new Organization("Org", "org"), new ProductCategory("CODE", "Category"), "SKU", "Product", null);
    private final ProductBatch batch = new ProductBatch(product, "BATCH", null);
    private final ProductBatch entity = new ProductBatch(product, "BATCH", null);
    private AnnotationConfigApplicationContext context;
    private ProductBatchService service;
    private MockMvc mvc;
    private static final String URL = "/api/product-batches";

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
        context.registerBean("productBatchAuth", ProductBatchAuthorizationService.class,
                () -> new ProductBatchAuthorizationService(new ProductAuthorizationService(memberships)));
        context.registerBean(ProductBatchService.class, () -> new ProductBatchService(repository, parents, auditRepository));
        context.refresh();
        service = context.getBean(ProductBatchService.class);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of()));
        mvc = MockMvcBuilders.standaloneSetup(new ProductBatchController(service, new ProductBatchMapper()))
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
            assertThrows(AccessDeniedException.class, () -> service.create(orgId, productId, "BATCH", null));
        } else {
            assertSame(entity, service.create(orgId, productId, "BATCH", null));
        }
        if (role == MembershipRole.OWNER || role == MembershipRole.ADMIN) {
            service.correctNumber(orgId, id, "CORRECTED", "Typing error", 0L);
            assertEquals("CORRECTED", entity.getBatchNumber());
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
        assertEquals("BATCH", audit.getOldNumber());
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
        assertThrows(BusinessException.class, () -> service.correctNumber(orgId, id, "BATCH", "Reason", 0L));
        when(repository.existsByProduct_IdAndBatchNumberAndIdNot(productId, "DUPLICATE", id)).thenReturn(true);
        assertStatus(409, () -> service.correctNumber(orgId, id, "DUPLICATE", "Reason", 0L));
        assertEquals("BATCH", entity.getBatchNumber());
        verifyNoInteractions(auditRepository);
        verify(repository, never()).flush();
    }

    @Test
    void auditFailurePreventsMutation() {
        allow(MembershipRole.OWNER);
        existing();
        when(auditRepository.save(any())).thenThrow(new IllegalStateException("Audit unavailable"));
        assertThrows(IllegalStateException.class, () -> service.correctNumber(orgId, id, "CORRECTED", "Reason", 0L));
        assertEquals("BATCH", entity.getBatchNumber());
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
        assertThrows(AccessDeniedException.class, () -> service.create(orgId, productId, "BATCH", null));
        assertThrows(AccessDeniedException.class, () -> service.findAll(orgId, productId));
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
                .andExpect(status().isOk()).andExpect(jsonPath("$.batchNumber").value("NEW"));
    }

    @Test
    void ordinaryUpdateOnlyChangesDateAndIsBlockedAfterFinalization() throws Exception {
        allow(MembershipRole.EDITOR);
        existing();
        service.update(orgId, id, LocalDate.of(2026, 2, 1), 0L);
        assertEquals("BATCH", entity.getBatchNumber());
        assertEquals(LocalDate.of(2026, 2, 1), entity.getManufacturedAt());
        verifyNoInteractions(auditRepository);
        allow(MembershipRole.OWNER);
        service.finalizeProductionData(orgId, id, 0L);
        assertNotNull(entity.getProductionDataFinalizedAt());
        assertStatus(409, () -> service.update(orgId, id, null, 0L));
        assertStatus(409, () -> service.finalizeProductionData(orgId, id, 0L));
        assertThrows(BusinessException.class, () -> entity.updateManufacturedAt(null));
    }

    @ParameterizedTest
    @EnumSource(value = MembershipRole.class, names = {"EDITOR", "VIEWER"})
    void ordinaryMembersCannotFinalize(MembershipRole role) {
        allow(role);
        assertThrows(AccessDeniedException.class, () -> service.finalizeProductionData(orgId, id, 0L));
        verifyNoInteractions(repository, auditRepository);
    }

    @Test
    void httpRejectsBatchNumberInOrdinaryUpdate() throws Exception {
        allow(MembershipRole.OWNER);
        existing();
        mvc.perform(put(URL + "/" + id).param("organizationId", orgId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"batchNumber\":\"CHANGED\",\"manufacturedAt\":\"2026-02-01\"}"))
                .andExpect(status().isBadRequest());
        assertEquals("BATCH", entity.getBatchNumber());
        verifyNoInteractions(auditRepository);
        mvc.perform(put(URL + "/" + id).param("organizationId", orgId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"manufacturedAt\":\"2026-02-01\",\"expectedVersion\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.batchNumber").value("BATCH"));
        mvc.perform(post(URL + "/" + id + "/finalize-production-data").param("organizationId", orgId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.productionDataFinalizedAt").isNotEmpty());
        mvc.perform(put(URL + "/" + id).param("organizationId", orgId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"manufacturedAt\":null,\"expectedVersion\":0}"))
                .andExpect(status().isConflict());
    }

    @Test
    void missingParentAndInvalidCreateCannotPersist() {
        allow(MembershipRole.OWNER);
        assertStatus(404, () -> service.create(orgId, productId, "BATCH", null));
        assertStatus(404, () -> service.findAll(orgId, productId));
        assertThrows(InvalidParameterException.class, () -> service.create(orgId, productId, " ", null));
        assertThrows(InvalidParameterException.class, () -> service.create(orgId, null, "BATCH", null));
        verifyNoInteractions(repository, auditRepository);
    }

    @Test
    void duplicateCreateStillConflicts() {
        allow(MembershipRole.OWNER);
        existing();
        when(repository.existsByProduct_IdAndBatchNumber(productId, "BATCH")).thenReturn(true);
        assertStatus(409, () -> service.create(orgId, productId, "BATCH", null));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void listingAndReadingStillMapDtos() throws Exception {
        allow(MembershipRole.VIEWER);
        existing();
        when(repository.findAllByProduct_Organization_IdAndProduct_Id(orgId, productId)).thenReturn(List.of(entity)).thenReturn(List.of());
        mvc.perform(get(URL + "/" + id).param("organizationId", orgId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.batchNumber").value("BATCH"));
        mvc.perform(get(URL).param("organizationId", orgId.toString()).param("productId", productId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id.toString()));
        mvc.perform(get(URL).param("organizationId", orgId.toString()).param("productId", productId.toString()))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void ordinaryUpdateRequiresCurrentVersionAndUsesStableApiErrors() throws Exception {
        allow(MembershipRole.OWNER);
        existing();
        mvc.perform(put(URL + "/" + id).param("organizationId", orgId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"manufacturedAt\":null}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.expectedVersion").exists());
        mvc.perform(put(URL + "/" + id).param("organizationId", orgId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"manufacturedAt\":null,\"expectedVersion\":1}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"))
                .andExpect(jsonPath("$.message").value("Record was changed or deleted by another request"))
                .andExpect(jsonPath("$.status").value(409)).andExpect(jsonPath("$.timestamp").isNotEmpty());
        verify(repository, never()).flush();
        service.finalizeProductionData(orgId, id, 0L);
        mvc.perform(put(URL + "/" + id).param("organizationId", orgId.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"manufacturedAt\":null,\"expectedVersion\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PRODUCTION_DATA_FINALIZED"));
        mvc.perform(get(URL + "/" + UUID.randomUUID()).param("organizationId", orgId.toString()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PRODUCT_BATCH_NOT_FOUND"));
    }

    private void existing() {
        when(parents.findByOrganization_IdAndId(orgId, productId)).thenReturn(Optional.of(product));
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
