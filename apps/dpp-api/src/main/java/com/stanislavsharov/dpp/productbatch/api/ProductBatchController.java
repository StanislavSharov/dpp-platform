package com.stanislavsharov.dpp.productbatch.api;

import com.stanislavsharov.dpp.productbatch.api.dto.*;
import com.stanislavsharov.dpp.productbatch.application.ProductBatchService;
import jakarta.validation.Valid;
import com.stanislavsharov.dpp.common.api.NumberCorrectionRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/product-batches")
public class ProductBatchController {
    private final ProductBatchService service;
    private final ProductBatchMapper mapper;

    public ProductBatchController(ProductBatchService service, ProductBatchMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<ProductBatchResponse> create(@Valid @RequestBody CreateProductBatchRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(
                service.create(request.organizationId(), request.productId(), request.batchNumber(), request.manufacturedAt())));
    }

    @GetMapping
    public ResponseEntity<List<ProductBatchResponse>> findAll(@RequestParam UUID organizationId, @RequestParam UUID productId) {
        return ResponseEntity.ok(service.findAll(organizationId, productId).stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductBatchResponse> findById(@RequestParam UUID organizationId, @PathVariable UUID id) {
        return ResponseEntity.ok(mapper.toResponse(service.findById(organizationId, id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductBatchResponse> update(@RequestParam UUID organizationId, @PathVariable UUID id,
                                               @Valid @RequestBody UpdateProductBatchRequest request) {
        return ResponseEntity.ok(mapper.toResponse(service.update(organizationId, id, request.manufacturedAt(), request.expectedVersion())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@RequestParam UUID organizationId, @PathVariable UUID id) {
        service.delete(organizationId, id);
        return ResponseEntity.noContent().build();
    }
    @PostMapping("/{id}/number-corrections")
    public ResponseEntity<ProductBatchResponse> correctNumber(@RequestParam UUID organizationId, @PathVariable UUID id,
                                                       @Valid @RequestBody NumberCorrectionRequest request) {
        return ResponseEntity.ok(mapper.toResponse(service.correctNumber(organizationId, id,
                request.newNumber(), request.reason(), request.expectedVersion())));
    }

    @PostMapping("/{id}/finalize-production-data")
    public ResponseEntity<ProductBatchResponse> finalizeProductionData(@RequestParam UUID organizationId, @PathVariable UUID id,
                                                                       @Valid @RequestBody FinalizeProductBatchRequest request) {
        return ResponseEntity.ok(mapper.toResponse(service.finalizeProductionData(organizationId, id, request.expectedVersion())));
    }

}
