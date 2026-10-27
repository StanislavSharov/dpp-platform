package com.stanislavsharov.dpp.passportschema.application;

import com.stanislavsharov.dpp.product_category.application.ProductCategoryAuthorizationService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service("passportSchemaAuth")
public class PassportSchemaAuthorizationService {
    private final ProductCategoryAuthorizationService authorization;

    public PassportSchemaAuthorizationService(ProductCategoryAuthorizationService authorization) {
        this.authorization = authorization;
    }

    public boolean canRead(Authentication authentication) {
        return authorization.canFindAll(authentication);
    }

    public boolean canCreate(Authentication authentication) {
        return authorization.canCreate(authentication);
    }

    public boolean canUpdate(Authentication authentication) {
        return authorization.canCreate(authentication);
    }

    public boolean canDelete(Authentication authentication) {
        return authorization.canCreate(authentication);
    }
}
