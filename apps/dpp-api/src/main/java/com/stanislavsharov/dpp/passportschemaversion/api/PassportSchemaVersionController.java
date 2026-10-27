package com.stanislavsharov.dpp.passportschemaversion.api;

import com.stanislavsharov.dpp.passportschemaversion.api.dto.*;
import com.stanislavsharov.dpp.passportschemaversion.application.PassportSchemaVersionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/passport-schemas/{schemaId}/versions")
public class PassportSchemaVersionController {
    private final PassportSchemaVersionService service;
    private final PassportSchemaVersionMapper mapper;

    public PassportSchemaVersionController(PassportSchemaVersionService service, PassportSchemaVersionMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @GetMapping
    public ResponseEntity<List<PassportSchemaVersionResponse>> findAll(@PathVariable UUID schemaId) {
        return ResponseEntity.ok(service.findAllBySchema_IdOrderByVersionNumberDesc(schemaId)
                .stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/{versionNumber}")
    public ResponseEntity<PassportSchemaVersionResponse> findByVersionNumber(
            @PathVariable UUID schemaId, @PathVariable int versionNumber) {
        return ResponseEntity.ok(mapper.toResponse(service.findBySchema_IdAndVersionNumber(schemaId, versionNumber)));
    }

    @GetMapping("/exists")
    public ResponseEntity<Boolean> exists(@PathVariable UUID schemaId) {
        return ResponseEntity.ok(service.existsBySchema_Id(schemaId));
    }

    @GetMapping("/max-version-number")
    public ResponseEntity<Integer> findMaxVersionNumber(@PathVariable UUID schemaId) {
        return ResponseEntity.ok(service.findMaxVersionNumber(schemaId));
    }
}
