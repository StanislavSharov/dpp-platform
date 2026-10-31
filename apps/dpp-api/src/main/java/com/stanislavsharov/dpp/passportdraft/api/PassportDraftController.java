package com.stanislavsharov.dpp.passportdraft.api;

import com.stanislavsharov.dpp.passportdraft.api.dto.*;
import com.stanislavsharov.dpp.passportdraft.application.PassportDraftService;
import com.stanislavsharov.dpp.passport.api.PassportMapper;
import com.stanislavsharov.dpp.passport.api.dto.PassportResponse;
import com.stanislavsharov.dpp.passportdraft.application.DraftValidationResult;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/passports/{passportId}/drafts")
public class PassportDraftController {
    private final PassportDraftService service;
    private final PassportDraftMapper mapper;
    private final PassportMapper passportMapper;

    public PassportDraftController(PassportDraftService service, PassportDraftMapper mapper, PassportMapper passportMapper) {
        this.service = service;
        this.mapper = mapper;
        this.passportMapper = passportMapper;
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

    @PostMapping("/{draftId}/validate")
    public ResponseEntity<DraftValidationResult> validate(@RequestParam UUID organizationId, @PathVariable UUID passportId,
                                                         @PathVariable UUID draftId, @Valid @RequestBody DraftActionRequest request) {
        return ResponseEntity.ok(service.validateDraft(organizationId, passportId, draftId, request.expectedVersion()));
    }

    @PostMapping("/{draftId}/publish")
    public ResponseEntity<PassportResponse> publish(@RequestParam UUID organizationId, @PathVariable UUID passportId,
                                                    @PathVariable UUID draftId, @Valid @RequestBody DraftActionRequest request) {
        return ResponseEntity.ok(passportMapper.toResponse(
                service.publishDraft(organizationId, passportId, draftId, request.expectedVersion())));
    }
}
