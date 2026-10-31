package com.stanislavsharov.dpp.passport.api;

import com.stanislavsharov.dpp.passport.api.dto.CreatePassportRequest;
import com.stanislavsharov.dpp.passport.api.dto.PassportResponse;
import com.stanislavsharov.dpp.passport.application.PassportService;
import com.stanislavsharov.dpp.passport.qr.QrCodeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/passports")
public class PassportController {
    private final PassportService service;
    private final PassportMapper mapper;

    public PassportController(PassportService service, PassportMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<PassportResponse> create(@Valid @RequestBody CreatePassportRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(
                service.create(request.organizationId(), request.productId())));
    }

    @GetMapping
    public ResponseEntity<List<PassportResponse>> findAll(@RequestParam UUID organizationId) {
        return ResponseEntity.ok(service.findAll(organizationId).stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PassportResponse> findById(@RequestParam UUID organizationId, @PathVariable UUID id) {
        return ResponseEntity.ok(mapper.toResponse(service.findById(organizationId, id)));
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<PassportResponse> findByProductId(@RequestParam UUID organizationId,
                                                          @PathVariable UUID productId) {
        return ResponseEntity.ok(mapper.toResponse(service.findByProductId(organizationId, productId)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@RequestParam UUID organizationId, @PathVariable UUID id) {
        service.delete(organizationId, id);
        return ResponseEntity.noContent().build();
    }
    @GetMapping("/{id}/qr")
    public ResponseEntity<PassportResponse> getQrCode (@PathVariable UUID id) {
        service.findPublished(id);

    }
}
