package com.stanislavsharov.dpp.bulkimport.api;

import com.stanislavsharov.dpp.bulkimport.api.dto.*;
import com.stanislavsharov.dpp.bulkimport.application.AiMappingService;
import com.stanislavsharov.dpp.bulkimport.application.BulkImportJobService;
import jakarta.validation.Valid;
import com.stanislavsharov.dpp.bulkimport.application.BulkImportService;
import com.stanislavsharov.dpp.common.api.InvalidParameterException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/bulk-imports")
public class BulkImportController {
    private final BulkImportService service;
    private final AiMappingService aiMappingService;
    private final BulkImportJobService jobService;



    public BulkImportController(BulkImportService service,
                                AiMappingService aiMappingService,
                                BulkImportJobService jobService) {
        this.service = service;
        this.aiMappingService = aiMappingService;
        this.jobService = jobService;

    }

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CsvReadResult> readPreview(
            @RequestParam UUID organizationId, @RequestPart("file") MultipartFile file) throws IOException {
        try (var input = file.getInputStream()) {
            return ResponseEntity.ok(service.readPreview(organizationId, input));
        }
    }

    @PostMapping(value = "/single-preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> singlePreview(@RequestParam UUID organizationId,
            @RequestParam UUID categoryId, @RequestParam UUID schemaVersionId,
            @RequestPart("file") MultipartFile file, @RequestPart("mapping") Map<String, String> mapping) throws IOException {
        try (var input = file.getInputStream()) {
            return ResponseEntity.ok(service.mapSingle(organizationId, categoryId, schemaVersionId, mapping, input));
        }
    }

    @PostMapping("/mapping/suggest")
    public ResponseEntity<AiMappingResponse> suggestMapping(@Valid @RequestBody AiMappingRequest request) {
        return ResponseEntity.ok(aiMappingService.suggestMapping(request.organizationId(), request.categoryId(),
                request.schemaVersionId(), request.columns()));
    }

    @PostMapping(value = "/headers", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CsvHeaderResult> readHeaders(@RequestParam UUID organizationId, @RequestPart("file") MultipartFile file) throws IOException {
        try (var input = file.getInputStream()) {
            return ResponseEntity.ok(service.readHeaders(organizationId, input));
        }
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BulkImportJobResponse> create(
            @RequestParam UUID organizationId, @RequestParam UUID categoryId,
            @RequestParam UUID schemaVersionId, @RequestPart("file") MultipartFile file,
            @RequestPart("mapping") Map<String, String> mapping) throws IOException {
        if (file.isEmpty()) throw new InvalidParameterException("CSV file cannot be empty");

        try (var input = file.getInputStream()) {
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(jobService.submit(organizationId, categoryId, schemaVersionId, mapping, input));
        }
    }

    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<BulkImportJobResponse> jobStatus(@RequestParam UUID organizationId,
                                                         @PathVariable UUID jobId) {
        return ResponseEntity.ok(jobService.findById(organizationId, jobId));
    }


}
