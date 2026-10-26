package com.stanislavsharov.dpp.product_category.persistence;

import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;
import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.annotation.DirtiesContext;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

// Only an isolated container; Hibernate generates the schema. No Flyway migrations are executed.
@DataJpaTest(properties = {"spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.email-verification.cleanup-cron=-"})
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ProductCategoryRepositoryIntegrationTest {
    @Container @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");
    @Autowired ProductCategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired OrganizationRepository organizations;
    @Autowired EntityManager entityManager;

    @Test
    void saveReloadUpdatePreservesCodeIdAndTimestamp() {
        ProductCategory saved = categories.saveAndFlush(new ProductCategory("CODE", "Name"));
        UUID id = saved.getId();
        var created = saved.getCreatedAt();
        assertNotNull(created);
        entityManager.clear();
        ProductCategory loaded = categories.findByCode("CODE").orElseThrow();
        assertEquals(id, loaded.getId());
        assertTrue(loaded.isActive());
        loaded.updateDetails("Updated", false);
        categories.flush();
        entityManager.clear();
        ProductCategory updated = categories.findById(id).orElseThrow();
        assertEquals("CODE", updated.getCode());
        assertEquals("Updated", updated.getName());
        assertFalse(updated.isActive());
        assertEquals(created, updated.getCreatedAt());
        assertEquals(id, categories.findByCode("CODE").orElseThrow().getId());
    }

    @Test
    void uniqueCodeIsEnforcedByDatabase() {
        categories.saveAndFlush(new ProductCategory("SAME", "First"));
        assertThrows(DataIntegrityViolationException.class,
                () -> categories.saveAndFlush(new ProductCategory("SAME", "Second")));
    }

    @Test
    void isUsedQueryChecksExactCategoryAcrossOrganizations() {
        ProductCategory used = categories.saveAndFlush(new ProductCategory("USED", "Used"));
        ProductCategory unused = categories.saveAndFlush(new ProductCategory("UNUSED", "Unused"));
        Organization first = organizations.saveAndFlush(new Organization("First", "first"));
        Organization second = organizations.saveAndFlush(new Organization("Second", "second"));
        products.saveAndFlush(new Product(first, used, "SKU", "First product", null));
        products.saveAndFlush(new Product(second, used, "SKU", "Second product", null));
        entityManager.clear();
        assertTrue(categories.isUsedByProducts(used.getId()));
        assertFalse(categories.isUsedByProducts(unused.getId()));
        assertFalse(categories.isUsedByProducts(UUID.randomUUID()));
        assertEquals(2, categories.findAll().size());
    }

    @Test
    void databaseRejectsDeletingReferencedCategory() {
        ProductCategory used = categories.saveAndFlush(new ProductCategory("USED", "Used"));
        Organization org = organizations.saveAndFlush(new Organization("Org", "org"));
        products.saveAndFlush(new Product(org, used, "SKU", "Name", null));
        entityManager.clear();
        ProductCategory referenced = categories.findById(used.getId()).orElseThrow();
        assertThrows(DataIntegrityViolationException.class, () -> {
            categories.delete(referenced);
            categories.flush();
        });
    }

    @Test
    void categoryCanBeDeletedAfterLastProductIsDeleted() {
        ProductCategory category = categories.saveAndFlush(new ProductCategory("CODE", "Name"));
        Organization org = organizations.saveAndFlush(new Organization("Org", "org"));
        Product product = products.saveAndFlush(new Product(org, category, "SKU", "Name", null));
        products.delete(product);
        products.flush();
        assertFalse(categories.isUsedByProducts(category.getId()));
        categories.delete(category);
        categories.flush();
        entityManager.clear();
        assertTrue(categories.findById(category.getId()).isEmpty());
        assertTrue(organizations.findById(org.getId()).isPresent());
    }
}
