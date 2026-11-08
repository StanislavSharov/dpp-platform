package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.parsing.CsvReader;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.product.application.ProductService;
import com.stanislavsharov.dpp.product.domain.Product;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BulkImportServiceTest {
    private final ProductService products = mock(ProductService.class);
    private final com.stanislavsharov.dpp.passportdraft.application.PassportDraftService drafts = mock(com.stanislavsharov.dpp.passportdraft.application.PassportDraftService.class);
    private final com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository schemas = mock(com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository.class);
    private final BulkImportService service = new BulkImportService(new CsvReader(), products, drafts, schemas);
    private final UUID schemaVersion = UUID.randomUUID();
    private final UUID organization = UUID.randomUUID(), category = UUID.randomUUID();
    private final Map<String, String> mapping = Map.of("SKU", "product.identifier", "Model", "product.name");
    @org.junit.jupiter.api.BeforeEach
    void schemaFixture() {
        var productCategory = mock(com.stanislavsharov.dpp.product_category.domain.ProductCategory.class);
        when(productCategory.getId()).thenReturn(category);
        var schema = new com.stanislavsharov.dpp.passportschema.domain.PassportSchema(productCategory, "test", "Test");
        var version = new com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion(schema, 1,
                Map.of("properties", Map.of("voltage", Map.of("type", "number"),
                        "count", Map.of("type", "integer"), "serial", Map.of("type", "string"),
                        "active", Map.of("type", "boolean"))));
        when(schemas.findById(schemaVersion)).thenReturn(java.util.Optional.of(version));
    }

    @Test
    void convertsMappedValuesBySchemaAndPreservesStrings() throws Exception {
        var product = mock(Product.class);
        var draft = mock(com.stanislavsharov.dpp.passportdraft.domain.PassportDraft.class);
        var passport = mock(com.stanislavsharov.dpp.passport.domain.Passport.class);
        when(products.createProduct(any(), eq(organization), eq(category), anyString(), anyString(), isNull())).thenReturn(product);
        when(drafts.createForProduct(eq(organization), isNull(), eq(schemaVersion), anyString(), anyMap())).thenReturn(draft);
        when(draft.getPassport()).thenReturn(passport);
        var fields = new java.util.HashMap<>(mapping);
        fields.put("Voltage", "passport.voltage"); fields.put("Count", "passport.count");
        fields.put("Serial", "passport.serial"); fields.put("Active", "passport.active");
        service.create(organization, category, schemaVersion, fields,
                csv("SKU,Model,Voltage,Count,Serial,Active,Extra\nA,Name,3.6,5000,001234,true,1234"));
        verify(drafts).createForProduct(organization, null, schemaVersion, "A", Map.of(
                "voltage", new java.math.BigDecimal("3.6"), "count", new java.math.BigInteger("5000"),
                "serial", "001234", "active", true, "Extra", "1234"));
    }

    @Test
    void rejectsUnknownFieldsEmptyCsvAndInvalidTypedValuesBeforeWriting() {
        assertThrows(InvalidParameterException.class, () -> service.create(organization, category, schemaVersion,
                mapping, csv("SKU,Model\n")));
        for (var entry : Map.of("missing", "123", "voltage", "NaN", "count", "1.2", "active", "yes").entrySet()) {
            var fields = new java.util.HashMap<>(mapping);
            fields.put("Value", "passport." + entry.getKey());
            assertThrows(InvalidParameterException.class, () -> service.create(organization, category, schemaVersion,
                    fields, csv("SKU,Model,Value\nA,Name," + entry.getValue())));
        }
        verifyNoInteractions(products, drafts);
    }
    private ByteArrayInputStream csv(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void mapsByColumnNameAndKeepsOnlyAdditionalColumnsAsJsonStrings() throws Exception {
        var product = mock(Product.class);
        UUID productId = UUID.randomUUID(), passportId = UUID.randomUUID(), draftId = UUID.randomUUID();
        when(product.getId()).thenReturn(productId);
        var draft = mock(com.stanislavsharov.dpp.passportdraft.domain.PassportDraft.class);
        var passport = mock(com.stanislavsharov.dpp.passport.domain.Passport.class);
        when(draft.getPassport()).thenReturn(passport);
        when(passport.getId()).thenReturn(passportId);
        when(draft.getId()).thenReturn(draftId);
        when(drafts.createForProduct(eq(organization), eq(productId), eq(schemaVersion), eq("BAT-1"), anyMap())).thenReturn(draft);
        when(products.createProduct(null, organization, category, "BAT-1", "Battery", null)).thenReturn(product);
        var result = service.create(organization, category, schemaVersion, mapping,
                csv("Model,capacityAh,SKU,note\n Battery ,100, BAT-1 ,\n"));
        assertEquals(1, result.size());
        assertEquals(productId, result.getFirst().productId());
        assertEquals(passportId, result.getFirst().passportId());
        assertEquals(draftId, result.getFirst().draftId());
        assertEquals(2, result.getFirst().rowNumber());
        verify(drafts).createForProduct(organization, productId, schemaVersion, "BAT-1", Map.of("capacityAh", "100", "note", ""));
        verify(products).createProduct(null, organization, category, "BAT-1", "Battery", null);
    }

    @Test
    void validatesAllRowsBeforeCreatingAnyProducts() {
        assertThrows(InvalidParameterException.class, () -> service.create(organization, category, schemaVersion, mapping,
                csv("SKU,Model\nBAT-1,Valid\nBAT-2,\n")));
        verifyNoInteractions(products);
    }

    @Test
    void rejectsDuplicateIdentifiersBeforeWriting() {
        assertThrows(InvalidParameterException.class, () -> service.create(organization, category, schemaVersion, mapping,
                csv("SKU,Model\nBAT-1,One\n BAT-1 ,Two\n")));
        verifyNoInteractions(products);
    }

    @Test
    void rejectsUnknownMissingAndRepeatedMappingTargets() {
        for (var invalid : java.util.List.of(Map.of("SKU", "product.identifier"),
                Map.of("SKU", "product.identifier", "Model", "passport.title"),
                Map.of("SKU", "product.identifier", "Model", "product.identifier"))) {
            assertThrows(InvalidParameterException.class, () -> service.create(organization, category, schemaVersion, invalid,
                    csv("SKU,Model\n1,Name")));
        }
        verifyNoInteractions(products);
    }

    @Test
    void rejectsMissingColumnsAndMalformedCsv() {
        for (String text : java.util.List.of("SKU,Other\n1,Name", "SKU,Model\n1", "SKU,Model\n\"broken", "SKU,SKU\n1,2")) {
            assertThrows(InvalidParameterException.class, () -> service.create(organization, category, schemaVersion, mapping, csv(text)));
        }
        verifyNoInteractions(products);
    }

    @Test
    void propagatesProductBusinessFailure() {
        var conflict = new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT);
        when(products.createProduct(null, organization, category, "BAT-1", "Name", null)).thenThrow(conflict);
        assertSame(conflict, assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.create(organization, category, schemaVersion, mapping, csv("SKU,Model\nBAT-1,Name"))));
    }
}
