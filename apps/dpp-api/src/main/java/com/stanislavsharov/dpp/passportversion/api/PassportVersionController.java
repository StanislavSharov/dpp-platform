package com.stanislavsharov.dpp.passportversion.api;

import com.stanislavsharov.dpp.common.jsonschema.ValidationResult;
import com.stanislavsharov.dpp.passportversion.api.dto.*;
import com.stanislavsharov.dpp.passportversion.application.PassportVersionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/passport-versions")
public class PassportVersionController {
    private final PassportVersionService service;
    private final PassportVersionMapper mapper;

    public PassportVersionController(PassportVersionService service, PassportVersionMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<PassportVersionResponse> create(@Valid @RequestBody CreatePassportVersionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(
                service.create(request.organizationId(), request.passportId(), request.schemaVersionId(), request.data())));
    }
    @PostMapping("/{id}/validate")
    public ResponseEntity<ValidationResult> validateVersion(
            @RequestParam UUID organizationId,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(
                service.validateVersion(organizationId, id)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<PassportVersionResponse> findById(@RequestParam UUID organizationId, @PathVariable UUID id) {
        return ResponseEntity.ok(mapper.toResponse(service.findById(organizationId, id)));
    }

    @GetMapping
    public ResponseEntity<List<PassportVersionResponse>> findAll(@RequestParam UUID organizationId,
                                                                @RequestParam UUID passportId) {
        return ResponseEntity.ok(service.findAll(organizationId, passportId).stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/latest")
    public ResponseEntity<PassportVersionResponse> findLatest(@RequestParam UUID organizationId,
                                                             @RequestParam UUID passportId) {
        return ResponseEntity.ok(mapper.toResponse(service.findLatest(organizationId, passportId)));
    }

    @GetMapping("/number/{versionNumber}")
    public ResponseEntity<PassportVersionResponse> findByVersionNumber(@RequestParam UUID organizationId,
                                                                      @RequestParam UUID passportId,
                                                                      @PathVariable int versionNumber) {
        return ResponseEntity.ok(mapper.toResponse(service.findByVersionNumber(organizationId, passportId, versionNumber)));
    }
}
