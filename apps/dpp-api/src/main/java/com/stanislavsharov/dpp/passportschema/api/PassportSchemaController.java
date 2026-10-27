package com.stanislavsharov.dpp.passportschema.api;

import com.stanislavsharov.dpp.passportschema.api.dto.*;
import com.stanislavsharov.dpp.passportschema.application.PassportSchemaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/passport-schemas")
public class PassportSchemaController {
    private final PassportSchemaService service;
    private final PassportSchemaMapper mapper;

    public PassportSchemaController(PassportSchemaService service, PassportSchemaMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<PassportSchemaResponse> create(@Valid @RequestBody CreatePassportSchemaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(
                service.create(request.categoryId(), request.code(), request.name())));
    }

    @GetMapping
    public ResponseEntity<List<PassportSchemaResponse>> findAll() {
        return ResponseEntity.ok(service.findAll().stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PassportSchemaResponse> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(mapper.toResponse(service.findById(id)));
    }

    @GetMapping("/category/{categoryId}")
    public ResponseEntity<List<PassportSchemaResponse>> findAllByCategoryId(@PathVariable UUID categoryId) {
        return ResponseEntity.ok(service.findAllByCategoryId(categoryId).stream().map(mapper::toResponse).toList());
    }

    @PutMapping("/{id}")
    public ResponseEntity<PassportSchemaResponse> update(@PathVariable UUID id,
                                                        @Valid @RequestBody UpdatePassportSchemaRequest request) {
        return ResponseEntity.ok(mapper.toResponse(service.update(id, request.name())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
