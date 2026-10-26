package com.stanislavsharov.dpp.product_category.api;

import com.stanislavsharov.dpp.product_category.api.dto.CreateProductCategoryRequest;
import com.stanislavsharov.dpp.product_category.api.dto.ProductCategoryResponse;
import com.stanislavsharov.dpp.product_category.api.dto.UpdateProductCategoryRequest;
import com.stanislavsharov.dpp.product_category.application.ProductCategoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/productscategory")
public class ProductCategoryController {
    private final ProductCategoryService productCategoryService;
    private final ProductCategoryMapper productCategoryMapper;

    public ProductCategoryController(ProductCategoryService productCategoryService,
                                     ProductCategoryMapper productCategoryMapper) {
        this.productCategoryService = productCategoryService;
        this.productCategoryMapper = productCategoryMapper;
    }

    @PostMapping
    public ResponseEntity<ProductCategoryResponse> createCategory(
            @Valid @RequestBody CreateProductCategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productCategoryMapper.toResponse(
                productCategoryService.createCategory(request.code(), request.name())));
    }

    @GetMapping
    public ResponseEntity<List<ProductCategoryResponse>> findAll() {
        return ResponseEntity.ok(productCategoryService.findAll().stream()
                .map(productCategoryMapper::toResponse)
                .toList());
    }

    @GetMapping("/{categoryId}")
    public ResponseEntity<ProductCategoryResponse> getCategoryById(@PathVariable UUID categoryId) {
        return ResponseEntity.ok(productCategoryMapper.toResponse(
                productCategoryService.getCategoryById(categoryId)));
    }

    @PutMapping("/{categoryId}")
    public ResponseEntity<ProductCategoryResponse> updateCategory(
            @PathVariable UUID categoryId, @Valid @RequestBody UpdateProductCategoryRequest request) {
        return ResponseEntity.ok(productCategoryMapper.toResponse(
                productCategoryService.updateCategory(categoryId, request.code(), request.name(), request.active())));
    }

    @DeleteMapping("/{categoryId}")
    public ResponseEntity<Void> deleteCategory(@PathVariable UUID categoryId) {
        productCategoryService.deleteCategory(categoryId);
        return ResponseEntity.noContent().build();
    }
}
