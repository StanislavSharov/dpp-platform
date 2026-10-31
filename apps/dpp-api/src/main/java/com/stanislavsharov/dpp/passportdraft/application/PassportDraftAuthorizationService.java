package com.stanislavsharov.dpp.passportdraft.application;

import com.stanislavsharov.dpp.passport.application.PassportAuthorizationService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service("passportDraftAuth")
public class PassportDraftAuthorizationService {
    private final PassportAuthorizationService authorization;

    public PassportDraftAuthorizationService(PassportAuthorizationService authorization) {
        this.authorization = authorization;
    }

    public boolean canRead(UUID organizationId, Authentication authentication) {
        return authorization.canRead(organizationId, authentication);
    }

    public boolean canCreate(UUID organizationId, Authentication authentication) {
        return authorization.canCreate(organizationId, authentication);
    }

    public boolean canUpdate(UUID organizationId, Authentication authentication) {
        return authorization.canCreate(organizationId, authentication);
    }

    public boolean canDelete(UUID organizationId, Authentication authentication) {
        return authorization.canCreate(organizationId, authentication);
    }

    public boolean canValidate(UUID organizationId, Authentication authentication) {
        return authorization.canCreate(organizationId, authentication);
    }

    public boolean canPublish(UUID organizationId, Authentication authentication) {
        return authorization.canDelete(organizationId, authentication);
    }
}
