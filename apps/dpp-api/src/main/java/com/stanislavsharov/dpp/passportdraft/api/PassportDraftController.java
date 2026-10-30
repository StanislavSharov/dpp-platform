package com.stanislavsharov.dpp.passportdraft.api;

import com.stanislavsharov.dpp.passportdraft.api.dto.*;
import com.stanislavsharov.dpp.passportdraft.application.PassportDraftService;
import com.stanislavsharov.dpp.passportversion.api.PassportVersionMapper;
import com.stanislavsharov.dpp.passportversion.api.dto.PassportVersionResponse;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/passports/{passportId}/drafts")
public class PassportDraftController {
    private final PassportDraftService service;
    private final PassportDraftMapper mapper;
    private final PassportVersionMapper versionMapper;

    public PassportDraftController(PassportDraftService service, PassportDraftMapper mapper, PassportVersionMapper versionMapper) {
        this.service = service;
        this.mapper = mapper;
        this.versionMapper = versionMapper;
    }

    @PostMapping
    public ResponseEntity<PassportDraftResponse> create(@RequestParam UUID organizationId, @PathVariable UUID passportId,
                                                        @Valid @RequestBody CreatePassportDraftRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(
                service.create(organizationId, passportId, request.schemaVersionId(), request.title(), request.data())));
    }

    @GetMapping
    public ResponseEntity<List<PassportDraftResponse>> findAll(@RequestParam UUID organizationId, @PathVariable UUID passportId) {
        return ResponseEntity.ok(service.findAll(organizationId, passportId).stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/{draftId}")
    public ResponseEntity<PassportDraftResponse> findById(@RequestParam UUID organizationId, @PathVariable UUID passportId,
                                                         @PathVariable UUID draftId) {
        return ResponseEntity.ok(mapper.toResponse(service.findById(organizationId, passportId, draftId)));
    }

    @PutMapping("/{draftId}")
    public ResponseEntity<PassportDraftResponse> update(@RequestParam UUID organizationId, @PathVariable UUID passportId,
                                                       @PathVariable UUID draftId, @Valid @RequestBody UpdatePassportDraftRequest request) {
        return ResponseEntity.ok(mapper.toResponse(service.update(organizationId, passportId, draftId,
                request.expectedVersion(), request.title(), request.data())));
    }

    @DeleteMapping("/{draftId}")
    public ResponseEntity<Void> delete(@RequestParam UUID organizationId, @PathVariable UUID passportId, @PathVariable UUID draftId) {
        service.delete(organizationId, passportId, draftId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{draftId}/submit")
    public ResponseEntity<PassportVersionResponse> submit(@RequestParam UUID organizationId, @PathVariable UUID passportId,
                                                          @PathVariable UUID draftId, @Valid @RequestBody SubmitPassportDraftRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(versionMapper.toResponse(
                service.submitDraft(organizationId, passportId, draftId, request.expectedVersion())));
    }
}
