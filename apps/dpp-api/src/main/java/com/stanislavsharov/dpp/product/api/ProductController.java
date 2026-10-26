package com.stanislavsharov.dpp.product.api;

import com.stanislavsharov.dpp.product.api.dto.CreateProductRequest;
import com.stanislavsharov.dpp.product.api.dto.ProductResponse;
import com.stanislavsharov.dpp.product.api.dto.UpdateProductRequest;
import com.stanislavsharov.dpp.product.application.ProductService;
import com.stanislavsharov.dpp.product.domain.Product;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService productService;
    private final ProductMapper productMapper;

    public ProductController(ProductService productService, ProductMapper productMapper) {
        this.productService = productService;
        this.productMapper = productMapper;
    }

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request,
                                                         Authentication authentication) {
        Product product = productService.createProduct(authentication, request.organizationId(),
                request.categoryId(), request.identifier(), request.name(), request.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(productMapper.toResponse(product));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductResponse> getProductById(@PathVariable UUID productId,
                                                         @RequestParam UUID organizationId,
                                                         Authentication authentication) {
        return ResponseEntity.ok(productMapper.toResponse(
                productService.getProductById(organizationId, productId, authentication)));
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getProducts(@RequestParam UUID organizationId,
                                                            Authentication authentication) {
        List<ProductResponse> products = productService.findAll(organizationId, authentication)
                .stream()
                .map(productMapper::toResponse)
                .toList();
        return ResponseEntity.ok(products);
    }

    @PutMapping("/{productId}")
    public ResponseEntity<ProductResponse> updateProduct(@PathVariable UUID productId,
                                                        @RequestParam UUID organizationId,
                                                        @Valid @RequestBody UpdateProductRequest request,
                                                        Authentication authentication) {
        return ResponseEntity.ok(productMapper.toResponse(productService.updateProduct(
                organizationId, productId, request.name(), request.description(), authentication)));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> deleteProduct(@PathVariable UUID productId,
                                             @RequestParam UUID organizationId,
                                             Authentication authentication) {
        productService.deleteProduct(organizationId, productId, authentication);
        return ResponseEntity.noContent().build();
    }
}
