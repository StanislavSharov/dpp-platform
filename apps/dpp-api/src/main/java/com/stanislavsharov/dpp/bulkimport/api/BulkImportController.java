package com.stanislavsharov.dpp.bulkimport.api;

import com.stanislavsharov.dpp.bulkimport.application.BulkImportService;
import com.stanislavsharov.dpp.bulkimport.api.dto.BulkImportRowResponse;
import com.stanislavsharov.dpp.bulkimport.api.dto.CsvHeaderResult;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/bulk-imports")
public class BulkImportController {
    private final BulkImportService service;

    public BulkImportController(BulkImportService service) {
        this.service = service;
    }

    @PostMapping(value = "/headers", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CsvHeaderResult> readHeaders(
            @RequestParam UUID organizationId, @RequestPart("file") MultipartFile file) throws IOException {
        try (var input = file.getInputStream()) {
            return ResponseEntity.ok(service.readHeaders(organizationId, input));
        }
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<BulkImportRowResponse>> create(
            @RequestParam UUID organizationId, @RequestParam UUID categoryId,
            @RequestParam UUID schemaVersionId, @RequestPart("file") MultipartFile file,
            @RequestPart("mapping") Map<String, String> mapping) throws IOException {
        if (file.isEmpty()) throw new InvalidParameterException("CSV file cannot be empty");
        try (var input = file.getInputStream()) {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(service.create(organizationId, categoryId, schemaVersionId, mapping, input));
        }
    }
}
