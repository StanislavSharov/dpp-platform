package com.stanislavsharov.dpp.product.persistence;

import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.organization.persistence.OrganizationRepository;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.annotation.DirtiesContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

// Flyway stays disabled: these tests verify JPA mappings and queries, not migration V5.
@DataJpaTest(properties = {"spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.email-verification.cleanup-cron=-"})
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ProductRepositoryIntegrationTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired private ProductRepository products;
    @Autowired private OrganizationRepository organizations;
    @Autowired private ProductCategoryRepository categories;
    @Autowired private EntityManager entityManager;

    private Organization organization;
    private ProductCategory category;

    @BeforeEach
    void setUp() {
        organization = organizations.saveAndFlush(new Organization("First organization", "first"));
        category = categories.saveAndFlush(new ProductCategory("ELECTRONICS", "Electronics"));
    }

    @Test
    void saveAndReloadPreservesFieldsAndRelationships() {
        String description = "Long product description. ".repeat(100);
        Product saved = products.saveAndFlush(new Product(organization, category, "SKU-1", "Laptop", description));
        UUID id = saved.getId();
        assertNotNull(id);
        entityManager.clear();

        Product loaded = products.findById(id).orElseThrow();

        assertNotSame(saved, loaded);
        assertEquals("SKU-1", loaded.getIdentifier());
        assertEquals("Laptop", loaded.getName());
        assertEquals(description, loaded.getDescription());
        assertEquals(organization.getId(), loaded.getOrganization().getId());
        assertEquals("First organization", loaded.getOrganization().getName());
        assertEquals(category.getId(), loaded.getCategory().getId());
        assertEquals("ELECTRONICS", loaded.getCategory().getCode());
        assertNotNull(loaded.getCreatedAt());
        assertNotNull(loaded.getUpdatedAt());
        assertEquals(0L, loaded.getVersion());
    }

    @Test
    void findAllReturnsMultipleProductsOnlyFromRequestedOrganization() {
        Organization other = organizations.saveAndFlush(new Organization("Other organization", "other"));
        ProductCategory otherCategory = categories.saveAndFlush(new ProductCategory("TEXTILES", "Textiles"));
        Product first = products.saveAndFlush(new Product(organization, category, "SKU-1", "Laptop", null));
        Product second = products.saveAndFlush(new Product(organization, otherCategory, "SKU-2", "Shirt", null));
        Product foreign = products.saveAndFlush(new Product(other, category, "SKU-3", "Phone", null));
        entityManager.clear();

        var result = products.findAllByOrganization_Id(organization.getId());
        assertEquals(2, result.size());
        assertEquals(Set.of(first.getId(), second.getId()),
                result.stream().map(Product::getId).collect(Collectors.toSet()));
        assertTrue(result.stream().allMatch(product -> product.getOrganization().getId().equals(organization.getId())));

        var otherResult = products.findAllByOrganization_Id(other.getId());
        assertEquals(1, otherResult.size());
        assertEquals(foreign.getId(), otherResult.getFirst().getId());
    }

    @Test
    void organizationWithoutProductsGetsEmptyList() {
        Organization other = organizations.saveAndFlush(new Organization("Other organization", "other"));
        products.saveAndFlush(new Product(other, category, "SKU-1", "Laptop", null));
        entityManager.clear();

        assertTrue(products.findAllByOrganization_Id(organization.getId()).isEmpty());
    }

    @Test
    void unknownOrganizationGetsEmptyList() {
        products.saveAndFlush(new Product(organization, category, "SKU-1", "Laptop", null));
        entityManager.clear();

        assertTrue(products.findAllByOrganization_Id(UUID.randomUUID()).isEmpty());
    }

    @Test
    void duplicateIdentifierWithinOrganizationIsRejectedEvenAcrossCategories() {
        ProductCategory otherCategory = categories.saveAndFlush(new ProductCategory("TEXTILES", "Textiles"));
        products.saveAndFlush(new Product(organization, category, "SAME-SKU", "Laptop", null));

        assertThrows(DataIntegrityViolationException.class, () -> products.saveAndFlush(
                new Product(organization, otherCategory, "SAME-SKU", "Shirt", null)));
    }

    @Test
    void sameIdentifierIsAllowedInDifferentOrganizations() {
        Organization other = organizations.saveAndFlush(new Organization("Other organization", "other"));
        Product first = products.saveAndFlush(new Product(organization, category, "SAME-SKU", "First", null));
        Product second = products.saveAndFlush(new Product(other, category, "SAME-SKU", "Second", null));
        entityManager.clear();

        assertNotEquals(first.getId(), second.getId());
        assertTrue(products.findById(first.getId()).isPresent());
        assertTrue(products.findById(second.getId()).isPresent());
    }

    @Test
    void descriptionCanBeNull() {
        Product saved = products.saveAndFlush(new Product(organization, category, "SKU-1", "Laptop", null));
        entityManager.clear();

        assertNull(products.findById(saved.getId()).orElseThrow().getDescription());
    }

    @Test
    void findByOrganizationAndIdReturnsOnlyMatchingProduct() {
        Product saved = products.saveAndFlush(new Product(organization, category, "SKU-1", "Laptop", null));
        Organization other = organizations.saveAndFlush(new Organization("Other organization", "other"));
        entityManager.clear();

        assertEquals(saved.getId(), products.findByOrganization_IdAndId(organization.getId(), saved.getId())
                .orElseThrow().getId());
        assertTrue(products.findByOrganization_IdAndId(other.getId(), saved.getId()).isEmpty());
    }

    @Test
    void findByOrganizationAndIdReturnsEmptyForMissingProduct() {
        assertTrue(products.findByOrganization_IdAndId(organization.getId(), UUID.randomUUID()).isEmpty());
    }

    @Test
    void deletingProductPreservesOrganizationAndCategory() {
        Product saved = products.saveAndFlush(new Product(organization, category, "SKU-1", "Laptop", null));

        products.deleteById(saved.getId());
        products.flush();
        entityManager.clear();

        assertTrue(products.findById(saved.getId()).isEmpty());
        assertTrue(organizations.findById(organization.getId()).isPresent());
        assertTrue(categories.findById(category.getId()).isPresent());
    }
    @Test
    void updatePersistsDetailsAndIncrementsVersion() {
        Product saved = products.saveAndFlush(new Product(organization, category, "SKU", "Old", "Description"));
        UUID id = saved.getId();
        long version = saved.getVersion();
        var createdAt = saved.getCreatedAt();
        entityManager.clear();
        Product loaded = products.findById(id).orElseThrow();
        loaded.updateDetails("Updated", null);
        products.flush();
        entityManager.clear();
        Product updated = products.findById(id).orElseThrow();
        assertEquals("Updated", updated.getName());
        assertNull(updated.getDescription());
        assertEquals(version + 1, updated.getVersion());
        assertEquals(createdAt, updated.getCreatedAt());
        assertFalse(updated.getUpdatedAt().isBefore(updated.getCreatedAt()));
    }

    @Test
    void staleDetachedUpdateIsRejectedByOptimisticLock() {
        Product stale = products.saveAndFlush(new Product(organization, category, "SKU", "Old", null));
        entityManager.clear();
        Product current = products.findById(stale.getId()).orElseThrow();
        current.updateDetails("First writer", null);
        products.flush();
        entityManager.clear();
        stale.updateDetails("Stale writer", null);
        assertThrows(org.springframework.dao.OptimisticLockingFailureException.class,
                () -> products.saveAndFlush(stale));
    }

    @Test
    void identifierExistenceCheckIsScopedToOrganization() {
        products.saveAndFlush(new Product(organization, category, "SKU", "Name", null));
        assertTrue(products.existsByOrganization_IdAndIdentifier(organization.getId(), "SKU"));
        assertFalse(products.existsByOrganization_IdAndIdentifier(organization.getId(), "OTHER"));
        assertFalse(products.existsByOrganization_IdAndIdentifier(UUID.randomUUID(), "SKU"));
    }
}
