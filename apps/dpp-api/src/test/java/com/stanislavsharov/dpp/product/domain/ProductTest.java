package com.stanislavsharov.dpp.product.domain;

import com.stanislavsharov.dpp.organization.domain.Organization;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ProductTest {
    private final Organization organization = new Organization("Organization", "organization");
    private final ProductCategory category = new ProductCategory("ELECTRONICS", "Electronics");

    @ParameterizedTest
    @EmptySource
    @ValueSource(strings = {" ", "   ", "\t\n\r", "\u2003"})
    void rejectsBlankIdentifier(String identifier) {
        var exception = assertThrows(IllegalArgumentException.class,
                () -> new Product(organization, category, identifier, "Laptop", null));
        assertEquals("identifier cannot be blank", exception.getMessage());
    }

    @ParameterizedTest
    @EmptySource
    @ValueSource(strings = {" ", "   ", "\t\n\r", "\u2003"})
    void rejectsBlankName(String name) {
        var exception = assertThrows(IllegalArgumentException.class,
                () -> new Product(organization, category, "SKU-1", name, null));
        assertEquals("name cannot be blank", exception.getMessage());
    }

    @Test
    void continuesToRejectNullIdentifierAndName() {
        assertThrows(NullPointerException.class, () -> new Product(organization, category, null, "Laptop", null));
        assertThrows(NullPointerException.class, () -> new Product(organization, category, "SKU-1", null, null));
    }

    @Test
    void acceptsNonBlankValuesWithoutChangingThem() {
        Product product = new Product(organization, category, "SKU 123", "Gaming Laptop", null);
        assertEquals("SKU 123", product.getIdentifier());
        assertEquals("Gaming Laptop", product.getName());
        assertNull(product.getDescription());
    }
    @Test
    void updateChangesOnlyEditableFields() {
        Product product = new Product(organization, category, "SKU", "Old", "Old description");
        product.updateDetails("New", null);
        assertEquals("New", product.getName());
        assertNull(product.getDescription());
        assertEquals("SKU", product.getIdentifier());
        assertSame(organization, product.getOrganization());
        assertSame(category, product.getCategory());
    }

    @Test
    void invalidUpdateDoesNotPartiallyMutateEntity() {
        Product product = new Product(organization, category, "SKU", "Old", "Old description");
        for (String name : new String[]{"", " ", "x".repeat(256)}) {
            assertThrows(IllegalArgumentException.class, () -> product.updateDetails(name, "Changed"));
            assertEquals("Old", product.getName());
            assertEquals("Old description", product.getDescription());
        }
        assertThrows(NullPointerException.class, () -> product.updateDetails(null, "Changed"));
    }

    @Test
    void rejectsMissingRelationships() {
        assertThrows(NullPointerException.class, () -> new Product(null, category, "SKU", "Name", null));
        assertThrows(NullPointerException.class, () -> new Product(organization, null, "SKU", "Name", null));
    }
}
