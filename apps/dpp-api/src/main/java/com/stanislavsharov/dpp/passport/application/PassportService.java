package com.stanislavsharov.dpp.passport.application;


import com.stanislavsharov.dpp.passport.domain.Passport;
import com.stanislavsharov.dpp.passport.persistence.PassportRepository;
import com.stanislavsharov.dpp.product.domain.Product;
import com.stanislavsharov.dpp.product.persistence.ProductRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class PassportService {

    private final PassportRepository passportRepository;
    private final ProductRepository productRepository;


    public PassportService(PassportRepository passportRepository, ProductRepository productRepository) {
        this.passportRepository = passportRepository;
        this.productRepository = productRepository;
    }

    @PreAuthorize("@passportAuth.canCreate(#organizationId, authentication)")
    @Transactional
    public Passport create(UUID organizationId, UUID productId) {
        requireId(productId, "productId");
        requireId(organizationId, "organizationId");

        Product product = productRepository.findByOrganization_IdAndId(organizationId, productId).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Product not found"));

        if(passportRepository.existsByProduct_Id(product.getId())){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Passport already exists for this product");

        }

        return passportRepository.saveAndFlush(new Passport(product));

    }

    @PreAuthorize("@passportAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public Passport findById (UUID organizationId, UUID id) {
        requireId(id, "id");
        requireId(organizationId, "organizationId");
        return passportRepository.findByProduct_Organization_IdAndId(organizationId, id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport not found"));
    }

    @PreAuthorize("@passportAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public Passport findByProductId(UUID organizationId, UUID productId) {
        requireId(productId, "productId");
        requireId(organizationId, "organizationId");

        return passportRepository.findByProduct_Organization_IdAndProduct_Id(organizationId,  productId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport not found"));

    }


    @PreAuthorize("@passportAuth.canRead(#organizationId, authentication)")
    @Transactional(readOnly = true)
    public List<Passport> findAll(UUID organizationId) {
        requireId(organizationId, "organizationId");
        return passportRepository.findAllByProduct_Organization_Id(organizationId);
    }

    @PreAuthorize("@passportAuth.canDelete(#organizationId, authentication)")
    @Transactional
    public void delete(UUID organizationId, UUID id) {
        requireId(organizationId, "organizationId");
        requireId(id, "id");
        Passport passport = passportRepository.findByProduct_Organization_IdAndId(organizationId, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Passport not found"));
        passportRepository.delete(passport);
        passportRepository.flush();
    }
}
