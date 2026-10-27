package com.stanislavsharov.dpp.productitem.persistence;

import com.stanislavsharov.dpp.batteryproductdata.domain.BatteryProductData;
import com.stanislavsharov.dpp.batteryproductdata.persistence.BatteryProductDataRepository;
import com.stanislavsharov.dpp.batteryproductdata.api.BatteryProductDataMapper;
import com.stanislavsharov.dpp.productbatch.domain.ProductBatch;
import com.stanislavsharov.dpp.productbatch.persistence.ProductBatchRepository;
import com.stanislavsharov.dpp.productbatch.api.ProductBatchMapper;
import com.stanislavsharov.dpp.productitem.domain.ProductItem;
import com.stanislavsharov.dpp.productitem.persistance.ProductItemRepository;
import com.stanislavsharov.dpp.productitem.api.ProductItemMapper;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.annotation.DirtiesContext;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

// Uses a disposable database and Hibernate DDL, never Flyway or the development database.
@DataJpaTest(properties = {"spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.email-verification.cleanup-cron=-"})
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ManufacturingRepositoryIntegrationTest {
    @Container @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");
    @Autowired BatteryProductDataRepository batteries;
    @Autowired ProductBatchRepository batches;
    @Autowired ProductItemRepository items;
    @Autowired ProductRepository products;
    @Autowired ProductCategoryRepository categories;
    @Autowired OrganizationRepository organizations;
    @Autowired EntityManager em;
    private Product product, otherProduct;
    private ProductBatch firstBatch, secondBatch;
    private UUID orgId;

    @BeforeEach
    void setUp() {
        Organization organization = organizations.saveAndFlush(new Organization("Org", "org"));
        orgId = organization.getId();
        ProductCategory category = categories.saveAndFlush(new ProductCategory("BATTERY", "Battery"));
        product = products.saveAndFlush(new Product(organization, category, "P1", "First", null));
        otherProduct = products.saveAndFlush(new Product(organization, category, "P2", "Second", null));
        firstBatch = batches.saveAndFlush(new ProductBatch(product, "B1", null));
        secondBatch = batches.saveAndFlush(new ProductBatch(product, "B2", LocalDate.of(2026, 1, 1)));
    }

    @Test
    void batteryIsOnePerProduct() {
        batteries.saveAndFlush(battery(product));
        assertTrue(batteries.existsByProduct_Id(product.getId()));
        assertThrows(DataIntegrityViolationException.class, () -> batteries.saveAndFlush(battery(product)));
    }

    @Test
    void batchNumberMayRepeatForAnotherProduct() {
        ProductBatch other = batches.saveAndFlush(new ProductBatch(otherProduct, "B1", null));
        assertNotEquals(firstBatch.getId(), other.getId());
        assertTrue(batches.existsByProduct_IdAndBatchNumber(product.getId(), "B1"));
        assertFalse(batches.existsByProduct_IdAndBatchNumberAndIdNot(product.getId(), "B1", firstBatch.getId()));
    }

    @Test
    void duplicateBatchInSameProductIsRejected() {
        assertThrows(DataIntegrityViolationException.class, () -> batches.saveAndFlush(new ProductBatch(product, "B1", null)));
    }

    @Test
    void duplicateSerialAcrossBatchesOfSameProductIsRejected() {
        items.saveAndFlush(new ProductItem(firstBatch, "SERIAL"));
        assertThrows(DataIntegrityViolationException.class, () -> items.saveAndFlush(new ProductItem(secondBatch, "SERIAL")));
    }

    @Test
    void serialCanRepeatForAnotherProduct() {
        ProductBatch other = batches.saveAndFlush(new ProductBatch(otherProduct, "B1", null));
        ProductItem first = items.saveAndFlush(new ProductItem(firstBatch, "SERIAL"));
        ProductItem second = items.saveAndFlush(new ProductItem(other, "SERIAL"));
        assertNotEquals(first.getId(), second.getId());
        assertEquals(otherProduct.getId(), second.getProduct().getId());
        assertFalse(items.existsByProduct_IdAndSerialNumberAndIdNot(product.getId(), "SERIAL", first.getId()));
    }

    @Test
    void queriesExcludeOtherOrganizationsAndRespectParent() {
        BatteryProductData data = batteries.saveAndFlush(battery(product));
        ProductItem item = items.saveAndFlush(new ProductItem(firstBatch, "SERIAL"));
        UUID foreign = UUID.randomUUID();
        em.clear();
        assertTrue(batteries.findByProduct_Organization_IdAndId(foreign, data.getId()).isEmpty());
        assertTrue(batches.findByProduct_Organization_IdAndId(foreign, firstBatch.getId()).isEmpty());
        assertTrue(items.findByProduct_Organization_IdAndId(foreign, item.getId()).isEmpty());
        assertTrue(batteries.findAllByProduct_Organization_IdAndProduct_Id(foreign, product.getId()).isEmpty());
        assertTrue(batches.findAllByProduct_Organization_IdAndProduct_Id(foreign, product.getId()).isEmpty());
        assertTrue(items.findAllByProduct_Organization_IdAndBatch_Id(foreign, firstBatch.getId()).isEmpty());
        assertEquals(1, batteries.findAllByProduct_Organization_IdAndProduct_Id(orgId, product.getId()).size());
        assertEquals(2, batches.findAllByProduct_Organization_IdAndProduct_Id(orgId, product.getId()).size());
        assertEquals(1, items.findAllByProduct_Organization_IdAndBatch_Id(orgId, firstBatch.getId()).size());
        assertTrue(items.findAllByProduct_Organization_IdAndBatch_Id(orgId, secondBatch.getId()).isEmpty());
    }

    @Test
    void updatesPersistAndIncrementVersions() {
        BatteryProductData data = batteries.saveAndFlush(battery(product));
        ProductItem item = items.saveAndFlush(new ProductItem(firstBatch, "SERIAL"));
        data.updateDetails("NMC", new BigDecimal("3.7"), BigDecimal.TEN, new BigDecimal("37"));
        firstBatch.updateDetails("RENAMED", LocalDate.of(2026, 2, 1));
        item.updateDetails("NEW-SERIAL");
        em.flush();
        em.clear();
        var loadedData = batteries.findById(data.getId()).orElseThrow();
        var loadedBatch = batches.findById(firstBatch.getId()).orElseThrow();
        var loadedItem = items.findById(item.getId()).orElseThrow();
        assertEquals("NMC", loadedData.getChemistry());
        assertEquals(0, new BigDecimal("3.7").compareTo(loadedData.getNominalVoltage()));
        assertEquals("RENAMED", loadedBatch.getBatchNumber());
        assertEquals(LocalDate.of(2026, 2, 1), loadedBatch.getManufacturedAt());
        assertEquals("NEW-SERIAL", loadedItem.getSerialNumber());
        assertEquals(1, loadedData.getVersion());
        assertEquals(1, loadedBatch.getVersion());
        assertEquals(1, loadedItem.getVersion());
        assertNotNull(loadedData.getCreatedAt());
        assertNotNull(loadedBatch.getUpdatedAt());
        assertNotNull(loadedItem.getCreatedAt());
        // Mapping after detachment must not need Open Session In View.
        em.clear();
        assertEquals(product.getId(), new BatteryProductDataMapper().toResponse(loadedData).productId());
        assertEquals(product.getId(), new ProductBatchMapper().toResponse(loadedBatch).productId());
        assertEquals(firstBatch.getId(), new ProductItemMapper().toResponse(loadedItem).batchId());
    }

    @Test
    void deletingBatchWithItemsIsRejected() {
        items.saveAndFlush(new ProductItem(firstBatch, "SERIAL"));
        em.clear();
        ProductBatch batch = batches.findById(firstBatch.getId()).orElseThrow();
        assertThrows(DataIntegrityViolationException.class, () -> { batches.delete(batch); batches.flush(); });
    }

    @Test
    void deleteChildrenDoesNotDeleteProduct() {
        BatteryProductData data = batteries.saveAndFlush(battery(product));
        ProductItem item = items.saveAndFlush(new ProductItem(firstBatch, "SERIAL"));
        items.delete(item);
        items.flush();
        batches.delete(firstBatch);
        batches.flush();
        batteries.delete(data);
        batteries.flush();
        em.clear();
        assertTrue(products.findById(product.getId()).isPresent());
        assertFalse(items.existsById(item.getId()));
        assertFalse(batches.existsById(firstBatch.getId()));
        assertFalse(batteries.existsById(data.getId()));
    }

    private BatteryProductData battery(Product product) {
        return new BatteryProductData(product, "LFP", new BigDecimal("3.2"), BigDecimal.TEN, new BigDecimal("32"));
    }
}
