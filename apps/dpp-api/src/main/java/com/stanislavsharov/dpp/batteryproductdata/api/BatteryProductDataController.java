package com.stanislavsharov.dpp.batteryproductdata.api;

import com.stanislavsharov.dpp.batteryproductdata.api.dto.*;
import com.stanislavsharov.dpp.batteryproductdata.application.BatteryProductDataService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/battery-product-data")
public class BatteryProductDataController {
    private final BatteryProductDataService service;
    private final BatteryProductDataMapper mapper;

    public BatteryProductDataController(BatteryProductDataService service, BatteryProductDataMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<BatteryProductDataResponse> create(@Valid @RequestBody CreateBatteryProductDataRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(
                service.create(request.organizationId(), request.productId(), request.chemistry(), request.nominalVoltage(), request.capacityAh(), request.energyWh())));
    }

    @GetMapping
    public ResponseEntity<List<BatteryProductDataResponse>> findAll(@RequestParam UUID organizationId, @RequestParam UUID productId) {
        return ResponseEntity.ok(service.findAll(organizationId, productId).stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<BatteryProductDataResponse> findById(@RequestParam UUID organizationId, @PathVariable UUID id) {
        return ResponseEntity.ok(mapper.toResponse(service.findById(organizationId, id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BatteryProductDataResponse> update(@RequestParam UUID organizationId, @PathVariable UUID id,
                                               @Valid @RequestBody UpdateBatteryProductDataRequest request) {
        return ResponseEntity.ok(mapper.toResponse(service.update(organizationId, id, request.chemistry(), request.nominalVoltage(), request.capacityAh(), request.energyWh(), request.expectedVersion())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@RequestParam UUID organizationId, @PathVariable UUID id) {
        service.delete(organizationId, id);
        return ResponseEntity.noContent().build();
    }
}
