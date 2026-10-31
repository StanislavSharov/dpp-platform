package com.stanislavsharov.dpp.passportdraft.api;

import com.stanislavsharov.dpp.passportdraft.api.dto.*;
import com.stanislavsharov.dpp.passportdraft.application.PassportDraftService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/products/{productId}/passport-drafts")
public class ProductPassportDraftController {
    private final PassportDraftService service;
    private final PassportDraftMapper mapper;

    public ProductPassportDraftController(PassportDraftService service, PassportDraftMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<PassportDraftResponse> create(@RequestParam UUID organizationId, @PathVariable UUID productId,
                                                        @Valid @RequestBody CreatePassportDraftRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(service.createForProduct(
                organizationId, productId, request.schemaVersionId(), request.title(), request.data())));
    }
}
