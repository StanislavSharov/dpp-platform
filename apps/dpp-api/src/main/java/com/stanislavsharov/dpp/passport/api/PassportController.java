package com.stanislavsharov.dpp.passport.api;

import com.google.zxing.WriterException;
import com.stanislavsharov.dpp.passport.api.dto.CreatePassportRequest;
import com.stanislavsharov.dpp.passport.api.dto.PassportResponse;
import com.stanislavsharov.dpp.passport.application.PassportService;
import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passport.qr.QrCodeService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/passports")
public class PassportController {
    private final PassportService service;
    private final PassportMapper mapper;
    private final QrCodeService qrCodeService;
    private final String frontendBaseUrl;


    public PassportController(PassportService service, PassportMapper mapper, QrCodeService qrCodeService,
                              @Value("${app.frontend.base-url}") String frontendBaseUrl) {
        this.service = service;
        this.mapper = mapper;
        this.qrCodeService = qrCodeService;
        this.frontendBaseUrl = frontendBaseUrl;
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
    @GetMapping(value = "/{id}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> getQrCode(
            @PathVariable UUID id
    ) throws WriterException {

        Passport passport = service.findPublished(id);

        String url = frontendBaseUrl.replaceAll("/+$", "")
                + "/p/" + passport.getId();

        byte[] png = qrCodeService.generatePng(url);

        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"passport-qr.png\"")
                .body(png);
    }
}
