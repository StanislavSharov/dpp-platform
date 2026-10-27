package com.stanislavsharov.dpp.productbatch.application;

import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import com.stanislavsharov.dpp.productbatch.persistence.ProductBatchRepository;
import com.stanislavsharov.dpp.productitem.domain.ProductItem;
import com.stanislavsharov.dpp.productitem.persistance.ProductItemRepository;
import com.stanislavsharov.dpp.productitem.application.ProductItemService;
import com.stanislavsharov.dpp.productitem.application.ProductItemAuthorizationService;
import com.stanislavsharov.dpp.product.application.ProductAuthorizationService;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import com.stanislavsharov.dpp.membership.domain.Membership;
import com.stanislavsharov.dpp.membership.domain.MembershipRole;
import com.stanislavsharov.dpp.membership.persistence.MembershipRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.annotation.DirtiesContext;
import com.stanislavsharov.dpp.common.domain.BusinessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.util.UUID;
import java.util.List;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

// Real service transactions and database constraints, with no test transaction hiding commit/rollback.
// Hibernate creates only the disposable container schema; Flyway stays disabled.
@DataJpaTest(properties = {"spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.email-verification.cleanup-cron=-"})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ProductBatchService.class, ProductItemService.class, ProductBatchAuthorizationService.class,
        ProductItemAuthorizationService.class, ProductAuthorizationService.class, NumberCorrectionIntegrationTest.Security.class})
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class NumberCorrectionIntegrationTest {
    @TestConfiguration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class Security {}

    @Container @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");
    @Autowired ProductBatchService batchService;
    @Autowired ProductItemService itemService;
    @Autowired ProductBatchRepository batches;
    @Autowired ProductItemRepository items;
    @Autowired ProductRepository products;
    @Autowired ProductCategoryRepository categories;
    @Autowired OrganizationRepository organizations;
    @Autowired MembershipRepository memberships;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;
    private UUID orgId, actorId;
    private Product product;
    private ProductBatch batch;
    private ProductItem item;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString();
        Organization org = organizations.saveAndFlush(new Organization("Org", suffix));
        orgId = org.getId();
        User user = users.saveAndFlush(new User(suffix + "@example.com", "hash"));
        actorId = user.getId();
        memberships.saveAndFlush(new Membership(user, org, MembershipRole.OWNER));
        ProductCategory category = categories.saveAndFlush(new ProductCategory(suffix, "Category"));
        product = products.saveAndFlush(new Product(org, category, "SKU", "Product", null));
        batch = batches.saveAndFlush(new ProductBatch(product, "BATCH", LocalDate.of(2026, 1, 1)));
        item = items.saveAndFlush(new ProductItem(batch, "SERIAL"));
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(actorId.toString(), null, List.of()));
    }

    @AfterEach
    void tearDown() { SecurityContextHolder.clearContext(); }

    @Test
    void correctionsCommitWithCompleteAuditAndIncrementVersion() {
        batchService.correctNumber(orgId, batch.getId(), "FIXED-BATCH", "Label typo", 0L);
        itemService.correctNumber(orgId, item.getId(), "FIXED-SERIAL", "Scan typo", 0L);
        ProductBatch updatedBatch = batches.findById(batch.getId()).orElseThrow();
        ProductItem updatedItem = items.findById(item.getId()).orElseThrow();
        assertEquals("FIXED-BATCH", updatedBatch.getBatchNumber());
        assertEquals("FIXED-SERIAL", updatedItem.getSerialNumber());
        assertEquals(1, updatedBatch.getVersion());
        assertEquals(1, updatedItem.getVersion());
        var audit = jdbc.queryForMap("select * from number_correction_audit where target_id = ?", item.getId());
        assertEquals("PRODUCT_ITEM", audit.get("target_type"));
        assertEquals("SERIAL", audit.get("old_number"));
        assertEquals("FIXED-SERIAL", audit.get("new_number"));
        assertEquals("Scan typo", audit.get("reason"));
        assertEquals(actorId, audit.get("actor_user_id"));
        assertEquals(orgId, audit.get("organization_id"));
        assertEquals(product.getId(), audit.get("product_id"));
        assertNotNull(audit.get("corrected_at"));
        assertEquals(0L, ((Number) audit.get("previous_version")).longValue());
    }

    @Test
    void outerTransactionRollbackUndoesBothCorrectionAndAudit() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status -> {
            batchService.correctNumber(orgId, batch.getId(), "FIXED-BATCH", "Typo", 0L);
            itemService.correctNumber(orgId, item.getId(), "FIXED-SERIAL", "Typo", 0L);
            throw new IllegalStateException("Abort operation");
        }));
        assertEquals("BATCH", batches.findById(batch.getId()).orElseThrow().getBatchNumber());
        assertEquals("SERIAL", items.findById(item.getId()).orElseThrow().getSerialNumber());
        assertEquals(0, auditCount(batch.getId()));
        assertEquals(0, auditCount(item.getId()));
    }

    @Test
    void duplicateAndStaleCorrectionsDoNotCreateAudit() {
        ProductBatch other = batches.saveAndFlush(new ProductBatch(product, "OTHER", null));
        items.saveAndFlush(new ProductItem(other, "TAKEN"));
        assertConflict(() -> batchService.correctNumber(orgId, batch.getId(), "OTHER", "Typo", 0L));
        assertConflict(() -> itemService.correctNumber(orgId, item.getId(), "TAKEN", "Typo", 0L));
        itemService.correctNumber(orgId, item.getId(), "FIXED", "Typo", 0L);
        assertConflict(() -> itemService.correctNumber(orgId, item.getId(), "STALE", "Typo", 0L));
        assertEquals(0, auditCount(batch.getId()));
        assertEquals(1, auditCount(item.getId()));
        assertEquals("FIXED", items.findById(item.getId()).orElseThrow().getSerialNumber());
    }

    @Test
    void finalizationPersistsAndBlocksDateChangesButAllowsAuditedCorrection() {
        batchService.update(orgId, batch.getId(), LocalDate.of(2026, 2, 1), 0L);
        batchService.finalizeProductionData(orgId, batch.getId(), 1L);
        assertConflict(() -> batchService.update(orgId, batch.getId(), null, 2L));
        assertConflict(() -> batchService.finalizeProductionData(orgId, batch.getId(), 2L));
        batchService.correctNumber(orgId, batch.getId(), "FIXED", "Original label was wrong", 2L);
        var persisted = batches.findById(batch.getId()).orElseThrow();
        assertNotNull(persisted.getProductionDataFinalizedAt());
        assertEquals(LocalDate.of(2026, 2, 1), persisted.getManufacturedAt());
        assertEquals("FIXED", persisted.getBatchNumber());
        assertEquals(1, auditCount(batch.getId()));
    }

    @Test
    void concurrentStaleDateUpdateCannotOverwriteFinalization() {
        ProductBatch stale = batches.findById(batch.getId()).orElseThrow();
        batchService.finalizeProductionData(orgId, batch.getId(), 0L);
        stale.updateManufacturedAt(LocalDate.of(2026, 3, 1));
        assertThrows(OptimisticLockingFailureException.class, () -> batches.saveAndFlush(stale));
        var persisted = batches.findById(batch.getId()).orElseThrow();
        assertNotNull(persisted.getProductionDataFinalizedAt());
        assertEquals(LocalDate.of(2026, 1, 1), persisted.getManufacturedAt());
    }

    @Test
    void deletingCorrectedItemPreservesAuditHistory() {
        itemService.correctNumber(orgId, item.getId(), "FIXED", "Typo", 0L);
        itemService.delete(orgId, item.getId());
        assertFalse(items.existsById(item.getId()));
        assertEquals(1, auditCount(item.getId()));
    }

    @Test
    void staleOrdinaryUpdateCannotOverwriteNewerDate() {
        batchService.update(orgId, batch.getId(), LocalDate.of(2026, 2, 1), 0L);
        assertConflict(() -> batchService.update(orgId, batch.getId(), LocalDate.of(2026, 3, 1), 0L));
        var persisted = batches.findById(batch.getId()).orElseThrow();
        assertEquals(LocalDate.of(2026, 2, 1), persisted.getManufacturedAt());
        assertEquals(1, persisted.getVersion());
        assertEquals(0, auditCount(batch.getId()));
    }

    private int auditCount(UUID id) {
        return jdbc.queryForObject("select count(*) from number_correction_audit where target_id = ?", Integer.class, id);
    }
    private void assertConflict(org.junit.jupiter.api.function.Executable action) {
        assertEquals(409, assertThrows(BusinessException.class, action).getError().getStatus());
    }
}
