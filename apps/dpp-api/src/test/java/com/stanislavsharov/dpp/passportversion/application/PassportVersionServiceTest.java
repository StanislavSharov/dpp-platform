package com.stanislavsharov.dpp.passportversion.application;

import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passport.persistence.PassportRepository;
import com.stanislavsharov.dpp.passportversion.domain.PassportVersion;
import com.stanislavsharov.dpp.passportversion.persistence.PassportVersionRepository;
import com.stanislavsharov.dpp.passportschema.domain.PassportSchema;
import com.stanislavsharov.dpp.passportschema.application.PassportSchemaService;
import com.stanislavsharov.dpp.passportschema.persistence.PassportSchemaRepository;
import com.stanislavsharov.dpp.passportschemaversion.domain.PassportSchemaVersion;
import com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product_category.domain.ProductCategory;
import com.stanislavsharov.dpp.product_category.persistence.ProductCategoryRepository;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PassportVersionServiceTest {
    private final PassportVersionRepository repository = mock(PassportVersionRepository.class);
    private final PassportRepository passports = mock(PassportRepository.class);
    private final PassportSchemaVersionRepository schemaVersions = mock(PassportSchemaVersionRepository.class);
    private final PassportVersionService service = new PassportVersionService(repository, passports, schemaVersions,
            new com.stanislavsharov.dpp.common.jsonschema.JsonSchemaValidator(tools.jackson.databind.json.JsonMapper.builder().build()));
    private final UUID organizationId = UUID.randomUUID(), passportId = UUID.randomUUID(), schemaVersionId = UUID.randomUUID();

    @Test
    void createsFirstAndNextSnapshotAfterLockingParent() {
        Passport passport = mock(Passport.class);
        Product product = mock(Product.class);
        ProductCategory category = mock(ProductCategory.class);
        when(category.getId()).thenReturn(UUID.randomUUID());
        when(product.getCategory()).thenReturn(category);
        when(passport.getProduct()).thenReturn(product);
        PassportSchemaVersion schemaVersion = new PassportSchemaVersion(new PassportSchema(category, "CODE", "Name"), 1, Map.of());
        when(passports.findByOrganizationIdAndIdForUpdate(organizationId, passportId)).thenReturn(Optional.of(passport));
        when(schemaVersions.findById(schemaVersionId)).thenReturn(Optional.of(schemaVersion));
        when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        PassportVersion first = service.create(organizationId, passportId, schemaVersionId, Map.of("capacityAh", 100));
        assertEquals(1, first.getVersionNumber());
        var order = inOrder(passports, repository);
        order.verify(passports).findByOrganizationIdAndIdForUpdate(organizationId, passportId);
        order.verify(repository).findFirstByPassport_Product_Organization_IdAndPassport_IdOrderByVersionNumberDesc(organizationId, passportId);
        when(repository.findFirstByPassport_Product_Organization_IdAndPassport_IdOrderByVersionNumberDesc(organizationId, passportId)).thenReturn(Optional.of(first));
        assertEquals(2, service.create(organizationId, passportId, schemaVersionId, Map.of()).getVersionNumber());
        assertEquals(100, first.getData().get("capacityAh"));
    }

    @Test
    void foreignOrMissingPassportStopsCreation() {
        var exception = assertThrows(ResponseStatusException.class,
                () -> service.create(organizationId, passportId, schemaVersionId, Map.of()));
        assertEquals(404, exception.getStatusCode().value());
        verifyNoInteractions(schemaVersions, repository);
    }

    @Test
    void nullDataRejectedBeforeDatabaseAccess() {
        assertThrows(InvalidParameterException.class,
                () -> service.create(organizationId, passportId, schemaVersionId, null));
        verifyNoInteractions(passports, schemaVersions, repository);
    }

    @Test
    void schemaWithVersionsCannotBeDeleted() {
        PassportSchemaRepository schemas = mock(PassportSchemaRepository.class);
        UUID id = UUID.randomUUID();
        when(schemas.findByIdForUpdate(id)).thenReturn(Optional.of(mock(PassportSchema.class)));
        when(schemaVersions.existsBySchema_Id(id)).thenReturn(true);
        var schemaService = new PassportSchemaService(schemas, mock(ProductCategoryRepository.class), schemaVersions);
        var exception = assertThrows(ResponseStatusException.class, () -> schemaService.delete(id));
        assertEquals(409, exception.getStatusCode().value());
        verify(schemas, never()).delete(any());
    }
}
