package com.stanislavsharov.dpp.passport.api;

import com.stanislavsharov.dpp.passport.api.dto.PublicPassportResponse;
import com.stanislavsharov.dpp.passport.application.PassportService;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/public/passports")
public class PublicPassportController {
    private final PassportService service;
    private final PassportMapper mapper;

    public PublicPassportController(PassportService service, PassportMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @GetMapping("/{passportId}")
    public PublicPassportResponse findPublished(@PathVariable UUID passportId) {
        return mapper.toPublicResponse(service.findPublished(passportId));
    }
}
