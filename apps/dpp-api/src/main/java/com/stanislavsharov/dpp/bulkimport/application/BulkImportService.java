package com.stanislavsharov.dpp.bulkimport.application;

import com.stanislavsharov.dpp.bulkimport.parsing.CsvReader;
import com.stanislavsharov.dpp.bulkimport.api.dto.BulkImportRowResponse;
import com.stanislavsharov.dpp.bulkimport.api.dto.CsvHeaderResult;
import com.stanislavsharov.dpp.bulkimport.api.dto.CsvReadResult;
import com.stanislavsharov.dpp.passportdraft.application.PassportDraftService;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import com.stanislavsharov.dpp.product.application.ProductService;
import com.stanislavsharov.dpp.product.domain.Product;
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

    public BulkImportService(CsvReader csvReader, ProductService productService, PassportDraftService draftService) {
        this.csvReader = csvReader;
        this.productService = productService;
        this.draftService = draftService;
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
        requireId(organizationId, "organizationId");
        requireId(categoryId, "categoryId");
        requireId(schemaVersionId, "schemaVersionId");
        if (mapping == null || mapping.isEmpty()) {
            throw new InvalidParameterException("Mapping cannot be empty");
        }
        if (input == null) {
            throw new InvalidParameterException("CSV input cannot be null");
        }
        Map<String, String> targets = new HashMap<>();
        for (var entry : mapping.entrySet()) {
            String column = entry.getKey();
            String target = entry.getValue();
            if (column == null || column.isBlank()) {
                throw new InvalidParameterException("Mapping column cannot be blank");
            }
            boolean passportTarget = target != null && target.startsWith("passport.")
                    && !target.substring("passport.".length()).isBlank();
            if (!"product.identifier".equals(target) && !"product.name".equals(target) && !passportTarget) {
                throw new InvalidParameterException("Unsupported mapping target: " + target);
            }
            if (targets.putIfAbsent(target, column) != null) {
                throw new InvalidParameterException("Multiple columns mapped to " + target);
            }
        }
        if (!targets.containsKey("product.identifier") || !targets.containsKey("product.name")) {
            throw new InvalidParameterException("Mapping must include product.identifier and product.name");
        }

        var csv = csvReader.readRows(input);
        if (!csv.errors().isEmpty()) {
            throw new InvalidParameterException(csv.errors().getFirst().message());
        }
        if (!csv.header().valid()) {
            throw new InvalidParameterException(csv.header().errors().getFirst().message());
        }
        List<String> headers = csv.header().headers();
        for (String column : targets.values()) {
            if (!headers.contains(column)) {
                throw new InvalidParameterException("Mapped CSV column not found: " + column);
            }
        }
        int identifierIndex = headers.indexOf(targets.get("product.identifier"));
        int nameIndex = headers.indexOf(targets.get("product.name"));
        Set<String> jsonKeys = new HashSet<>();
        for (int index = 0; index < headers.size(); index++) {
            if (index == identifierIndex || index == nameIndex) continue;
            String header = headers.get(index);
            String target = mapping.get(header);
            String key = target == null ? header : target.substring("passport.".length());
            if (!jsonKeys.add(key)) {
                throw new InvalidParameterException("Multiple CSV columns produce JSON field: " + key);
            }
        }
        List<PreparedProduct> prepared = new ArrayList<>();
        Set<String> identifiers = new HashSet<>();
        for (var row : csv.rows()) {
            if (!row.valid()) {
                throw new InvalidParameterException("CSV record " + row.rowNumber() + ": "
                        + row.errors().getFirst().message());
            }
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
            Map<String, Object> data = new LinkedHashMap<>();
            for (int index = 0; index < headers.size(); index++) {
                if (index != identifierIndex && index != nameIndex) {
                    String header = headers.get(index);
                    String target = mapping.get(header);
                    String value = row.values().get(index);
                    String key = target == null ? header : target.substring("passport.".length());
                    Object jsonValue = value;
                    // Convert only mapped values with JSON number syntax; preserve other CSV text.
                    String number = value.strip();
                    if (target != null && number.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")) {
                        try {
                            jsonValue = new java.math.BigDecimal(number);
                        } catch (NumberFormatException exception) {
                            throw new InvalidParameterException("CSV record " + row.rowNumber()
                                    + ": invalid number in column " + header);
                        }
                    }
                    data.put(key, jsonValue);
                }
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

    private record PreparedProduct(long rowNumber, String identifier, String name, Map<String, Object> data) {}
}
