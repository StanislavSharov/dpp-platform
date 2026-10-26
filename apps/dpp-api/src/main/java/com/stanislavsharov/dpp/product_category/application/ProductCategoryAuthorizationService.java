package com.stanislavsharov.dpp.product_category.application;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service("productCategoryAuth")
public class ProductCategoryAuthorizationService {

    public boolean canCreate(Authentication authentication) {
        // TODO: Define permission to create shared categories.
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public boolean canFindAll(Authentication authentication) {
        // TODO: Define permission to list shared categories.
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public boolean canFindById(UUID categoryId, Authentication authentication) {
        // TODO: Define permission to read a category.
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public boolean canUpdate(UUID categoryId, Authentication authentication) {
        // TODO: Define permission to update a category.
        throw new UnsupportedOperationException("Not implemented yet");
    }

    public boolean canDelete(UUID categoryId, Authentication authentication) {
        // TODO: Define permission to delete a category.
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
