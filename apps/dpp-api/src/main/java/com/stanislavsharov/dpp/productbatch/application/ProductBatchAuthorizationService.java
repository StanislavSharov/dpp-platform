package com.stanislavsharov.dpp.productbatch.application;

import com.stanislavsharov.dpp.product.application.ProductAuthorizationService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service("productBatchAuth")
public class ProductBatchAuthorizationService {
    private final ProductAuthorizationService productAuthorization;

    public ProductBatchAuthorizationService(ProductAuthorizationService productAuthorization) {
        this.productAuthorization = productAuthorization;
    }

    public boolean canRead(UUID organizationId, Authentication authentication) {
        return productAuthorization.canRead(organizationId, authentication);
    }

    public boolean canCreate(UUID organizationId, Authentication authentication) {
        return productAuthorization.canCreate(organizationId, authentication);
    }

    public boolean canUpdate(UUID organizationId, Authentication authentication) {
        return productAuthorization.canUpdate(organizationId, authentication);
    }

    public boolean canDelete(UUID organizationId, Authentication authentication) {
        return productAuthorization.canDelete(organizationId, authentication);
    }

    public boolean canCorrectNumber(UUID organizationId, Authentication authentication) {
        return productAuthorization.canDelete(organizationId, authentication);
    }

    public boolean canFinalize(UUID organizationId, Authentication authentication) {
        return productAuthorization.canDelete(organizationId, authentication);
    }

}
