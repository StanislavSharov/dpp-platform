package com.stanislavsharov.dpp.productitem.api;

import com.stanislavsharov.dpp.productitem.api.dto.*;
import com.stanislavsharov.dpp.productitem.application.ProductItemService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/product-items")
public class ProductItemController {
    private final ProductItemService service;
    private final ProductItemMapper mapper;

    public ProductItemController(ProductItemService service, ProductItemMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<ProductItemResponse> create(@Valid @RequestBody CreateProductItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(
                service.create(request.organizationId(), request.batchId(), request.serialNumber())));
    }

    @GetMapping
    public ResponseEntity<List<ProductItemResponse>> findAll(@RequestParam UUID organizationId, @RequestParam UUID batchId) {
        return ResponseEntity.ok(service.findAll(organizationId, batchId).stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductItemResponse> findById(@RequestParam UUID organizationId, @PathVariable UUID id) {
        return ResponseEntity.ok(mapper.toResponse(service.findById(organizationId, id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductItemResponse> update(@RequestParam UUID organizationId, @PathVariable UUID id,
                                               @Valid @RequestBody UpdateProductItemRequest request) {
        return ResponseEntity.ok(mapper.toResponse(service.update(organizationId, id, request.serialNumber())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@RequestParam UUID organizationId, @PathVariable UUID id) {
        service.delete(organizationId, id);
        return ResponseEntity.noContent().build();
    }
}
