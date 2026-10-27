package com.stanislavsharov.dpp.passport.application;

import com.stanislavsharov.dpp.product.application.ProductAuthorizationService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service("passportAuth")
public class PassportAuthorizationService {
    private final ProductAuthorizationService productAuthorization;

    public PassportAuthorizationService(ProductAuthorizationService productAuthorization) {
        this.productAuthorization = productAuthorization;
    }

    public boolean canRead(UUID organizationId, Authentication authentication) {
        return productAuthorization.canRead(organizationId, authentication);
    }

    public boolean canCreate(UUID organizationId, Authentication authentication) {
        return productAuthorization.canCreate(organizationId, authentication);
    }

    public boolean canDelete(UUID organizationId, Authentication authentication) {
        return productAuthorization.canDelete(organizationId, authentication);
    }
}
