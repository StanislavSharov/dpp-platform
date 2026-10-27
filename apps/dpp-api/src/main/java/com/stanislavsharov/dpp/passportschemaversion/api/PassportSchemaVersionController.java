package com.stanislavsharov.dpp.passportschemaversion.api;

import com.stanislavsharov.dpp.passportschemaversion.api.dto.*;
import com.stanislavsharov.dpp.passportschemaversion.application.PassportSchemaVersionService;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/passport-schema-versions")
public class PassportSchemaVersionController {
    private final PassportSchemaVersionService service;
    private final PassportSchemaVersionMapper mapper;

    public PassportSchemaVersionController(PassportSchemaVersionService service, PassportSchemaVersionMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<PassportSchemaVersionResponse> create(@Valid @RequestBody CreatePassportSchemaVersionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(service.create(request.schemaId(), request.definition())));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PassportSchemaVersionResponse> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(mapper.toResponse(service.findById(id)));
    }

    @GetMapping
    public ResponseEntity<List<PassportSchemaVersionResponse>> findAll(@RequestParam UUID schemaId) {
        return ResponseEntity.ok(service.findAll(schemaId)
                .stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/number/{versionNumber}")
    public ResponseEntity<PassportSchemaVersionResponse> findByVersionNumber(
            @RequestParam UUID schemaId, @PathVariable int versionNumber) {
        return ResponseEntity.ok(mapper.toResponse(service.findByVersionNumber(schemaId, versionNumber)));
    }

    @GetMapping("/latest")
    public ResponseEntity<PassportSchemaVersionResponse> findLatest(@RequestParam UUID schemaId) {
        return ResponseEntity.ok(mapper.toResponse(service.findLatest(schemaId)));
    }
}
