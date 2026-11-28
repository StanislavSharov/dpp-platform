package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.parsing.CsvReader;
import com.stanislavsharov.dpp.bulkimport.api.dto.BulkImportRowResponse;
import com.stanislavsharov.dpp.bulkimport.api.dto.CsvHeaderResult;
import com.stanislavsharov.dpp.bulkimport.api.dto.CsvReadResult;
import com.stanislavsharov.dpp.bulkimport.api.dto.CsvRowResult;
import com.stanislavsharov.dpp.passportdraft.application.PassportDraftService;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.product.application.ProductService;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.passportschemaversion.persistence.PassportSchemaVersionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class BulkImportService {
    private final CsvReader csvReader;
    private final ProductService productService;

    private final PassportDraftService draftService;
    private final PassportSchemaVersionRepository schemaVersions;

    public BulkImportService(CsvReader csvReader, ProductService productService, PassportDraftService draftService,
                             PassportSchemaVersionRepository schemaVersions) {
        this.csvReader = csvReader;
        this.productService = productService;
        this.draftService = draftService;
        this.schemaVersions = schemaVersions;
    }

    @PreAuthorize("@productAuth.canCreate(#organizationId, authentication)")
    public CsvHeaderResult readHeaders(UUID organizationId, InputStream input) throws IOException {
        requireId(organizationId, "organizationId");
        if (input == null) throw new InvalidParameterException("CSV input cannot be null");
        return csvReader.readHeaders(input);
    }

    @PreAuthorize("@productAuth.canCreate(#organizationId, authentication)")
    public CsvReadResult readPreview(UUID organizationId, InputStream input) throws IOException {
        requireId(organizationId, "organizationId");
        if (input == null) throw new InvalidParameterException("CSV input cannot be null");
        return csvReader.readSampleRows(input, 2);
    }

    @PreAuthorize("@productAuth.canCreate(#organizationId, authentication)")
    @Transactional(rollbackFor = IOException.class)
    public List<BulkImportRowResponse> create(UUID organizationId, UUID categoryId, UUID schemaVersionId,
                                        Map<String, String> mapping, InputStream input) throws IOException {
        var imported = prepareImport(organizationId, categoryId, schemaVersionId, mapping, input, ImportMode.BULK);
        var csv = imported.csv();
        int identifierIndex = imported.identifierIndex();
        int nameIndex = imported.nameIndex();
        List<PreparedProduct> prepared = new ArrayList<>();
        Set<String> identifiers = new HashSet<>();
        for (var row : csv.rows()) {
            var data = mapRow(imported, row);
            String identifier = row.values().get(identifierIndex).strip();
            String name = row.values().get(nameIndex).strip();
            if (identifier.isBlank() || identifier.length() > 100 || name.isBlank() || name.length() > 255) {
                throw new InvalidParameterException("CSV record " + row.rowNumber()
                        + ": identifier must have 1-100 characters and name must have 1-255 characters");
            }
            if (!identifiers.add(identifier)) {
                throw new InvalidParameterException("CSV record " + row.rowNumber()
                        + ": duplicate product identifier: " + identifier);
            }
            prepared.add(new PreparedProduct(row.rowNumber(), identifier, name, data));
        }

        List<BulkImportRowResponse> result = new ArrayList<>(prepared.size());
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        for (var row : prepared) {
            Product product = productService.createProduct(authentication, organizationId, categoryId,
                    row.identifier(), row.name(), null);
            var draft = draftService.createForProduct(organizationId, product.getId(), schemaVersionId,
                    row.identifier(), row.data());
            result.add(new BulkImportRowResponse(product.getId(), draft.getPassport().getId(),
                    draft.getId(), row.rowNumber()));
        }
        return List.copyOf(result);
    }

    /** Read-only conversion shared with bulk import. No Product or Draft is created. */
    @PreAuthorize("@productAuth.canCreate(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public Map<String, Object> mapSingle(UUID organizationId, UUID categoryId, UUID schemaVersionId,
                                          Map<String, String> mapping, InputStream input) throws IOException {
        var imported = prepareImport(organizationId, categoryId, schemaVersionId, mapping, input, ImportMode.SINGLE);
        return mapRow(imported, imported.csv().rows().getFirst());
    }

    private enum ImportMode { BULK, SINGLE }

    /** Shared preparation only: authorization stays on the public service methods. */
    private PreparedImport prepareImport(UUID organizationId, UUID categoryId, UUID schemaVersionId,
                                         Map<String, String> mapping, InputStream input, ImportMode mode) throws IOException {
        requireId(organizationId, "organizationId");
        requireId(categoryId, "categoryId");
        requireId(schemaVersionId, "schemaVersionId");
        if (mapping == null || (mode == ImportMode.BULK && mapping.isEmpty())) {
            throw new InvalidParameterException("Mapping cannot be empty");
        }
        if (input == null) {
            throw new InvalidParameterException("CSV input cannot be null");
        }
        var schemaVersion = schemaVersions.findById(schemaVersionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Schema version not found"));
        if (!schemaVersion.getSchema().getCategory().getId().equals(categoryId)) {
            throw new InvalidParameterException("Schema version does not belong to the selected category");
        }
        Object declaredProperties = schemaVersion.getDefinition().get("properties");
        Map<?, ?> properties = declaredProperties instanceof Map<?, ?> map ? map : Map.of();
        Map<String, String> propertyTypes = new HashMap<>();
        Map<String, String> targets = new HashMap<>();
        Map<String, String> normalizedMapping = new HashMap<>();
        for (var entry : mapping.entrySet()) {
            String column = entry.getKey();
            String target = entry.getValue();
            if (column == null || column.isBlank()) {
                throw new InvalidParameterException("Mapping column cannot be blank");
            }
            // Single-product UI explicitly includes blank targets for additional fields.
            // Bulk's existing contract still rejects explicit blank/null targets.
            if (mode == ImportMode.SINGLE && (target == null || target.isBlank())) continue;
            boolean productTarget = "product.identifier".equals(target) || "product.name".equals(target);
            boolean passportTarget = target != null && target.startsWith("passport.")
                    && properties.containsKey(target.substring("passport.".length()));
            if (!(mode == ImportMode.BULK && productTarget) && !passportTarget) {
                throw new InvalidParameterException("Unsupported mapping target: " + target);
            }
            if (targets.putIfAbsent(target, column) != null) {
                throw new InvalidParameterException("Multiple columns mapped to " + target);
            }
            normalizedMapping.put(column, target);
            if (passportTarget) {
                String field = target.substring("passport.".length());
                Object definition = properties.get(field);
                Object type = definition instanceof Map<?, ?> property ? property.get("type") : null;
                if (!(type instanceof String text) || !Set.of("string", "number", "integer", "boolean").contains(text)) {
                    throw new InvalidParameterException("Unsupported or missing CSV mapping type for passport." + field);
                }
                propertyTypes.put(field, (String) type);
            }
        }
        if (mode == ImportMode.BULK && (!targets.containsKey("product.identifier") || !targets.containsKey("product.name"))) {
            throw new InvalidParameterException("Mapping must include product.identifier and product.name");
        }

        var csv = mode == ImportMode.SINGLE ? csvReader.readSampleRows(input, 2) : csvReader.readRows(input);
        if (!csv.errors().isEmpty()) {
            throw new InvalidParameterException(csv.errors().getFirst().message());
        }
        if (!csv.header().valid()) {
            throw new InvalidParameterException(csv.header().errors().getFirst().message());
        }
        if (csv.rows().isEmpty()) {
            throw new InvalidParameterException("CSV must contain at least one data row");
        }
        if (mode == ImportMode.SINGLE && csv.rows().size() != 1) {
            throw new InvalidParameterException("CSV must contain exactly one data row");
        }
        List<String> headers = csv.header().headers();
        for (String column : mapping.keySet()) {
            if (!headers.contains(column)) {
                throw new InvalidParameterException("Mapped CSV column not found: " + column);
            }
        }
        int identifierIndex = mode == ImportMode.BULK ? headers.indexOf(targets.get("product.identifier")) : -1;
        int nameIndex = mode == ImportMode.BULK ? headers.indexOf(targets.get("product.name")) : -1;
        Set<String> jsonKeys = new HashSet<>();
        for (int index = 0; index < headers.size(); index++) {
            if (index == identifierIndex || index == nameIndex) continue;
            String header = headers.get(index);
            String target = normalizedMapping.get(header);
            String key = target == null ? header : target.substring("passport.".length());
            if (!jsonKeys.add(key)) {
                throw new InvalidParameterException("Multiple CSV columns produce JSON field: " + key);
            }
        }
        return new PreparedImport(csv, normalizedMapping, propertyTypes, identifierIndex, nameIndex);
    }

    private Map<String, Object> mapRow(PreparedImport imported, CsvRowResult row) {
        if (!row.valid()) {
            throw new InvalidParameterException("CSV record " + row.rowNumber() + ": "
                    + row.errors().getFirst().message());
        }
        var headers = imported.csv().header().headers();
        var mapping = imported.mapping();
        var propertyTypes = imported.propertyTypes();
        int identifierIndex = imported.identifierIndex();
        int nameIndex = imported.nameIndex();
        Map<String, Object> data = new LinkedHashMap<>();
        for (int index = 0; index < headers.size(); index++) {
            if (index != identifierIndex && index != nameIndex) {
                String header = headers.get(index);
                String target = mapping.get(header);
                String value = row.values().get(index);
                String key = target == null ? header : target.substring("passport.".length());
                Object jsonValue = value;
                if (target != null) {
                    String type = propertyTypes.get(key);
                    try {
                        jsonValue = convertValue(value, type);
                    } catch (IllegalArgumentException | ArithmeticException exception) {
                        throw new InvalidParameterException("CSV record " + row.rowNumber()
                                + ": column " + header + " must contain a valid " + type);
                    }
                }
                data.put(key, jsonValue);
            }
        }
        return data;
    }

    private record PreparedImport(CsvReadResult csv, Map<String, String> mapping,
                                  Map<String, String> propertyTypes, int identifierIndex, int nameIndex) {}

    private static Object convertValue(String value, String type) {
        return switch (type) {
            case "string" -> value;
            case "number" -> new java.math.BigDecimal(value.strip());
            case "integer" -> new java.math.BigDecimal(value.strip()).toBigIntegerExact();
            case "boolean" -> {
                String bool = value.strip();
                if (!"true".equals(bool) && !"false".equals(bool)) throw new IllegalArgumentException("Expected true or false");
                yield Boolean.valueOf(bool);
            }
            default -> throw new IllegalArgumentException("Unsupported type");
        };
    }

    private record PreparedProduct(long rowNumber, String identifier, String name, Map<String, Object> data) {}
}
