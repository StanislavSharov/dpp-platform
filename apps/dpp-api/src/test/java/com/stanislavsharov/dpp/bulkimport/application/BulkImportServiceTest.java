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
    private final BulkImportService service = new BulkImportService(new CsvReader(), products, drafts);
    private final UUID schemaVersion = UUID.randomUUID();
    private final UUID organization = UUID.randomUUID(), category = UUID.randomUUID();
    private final Map<String, String> mapping = Map.of("SKU", "product.identifier", "Model", "product.name");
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
