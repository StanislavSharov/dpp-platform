package com.stanislavsharov.dpp.passportversion.application;

import com.stanislavsharov.dpp.passport.application.PassportAuthorizationService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service("passportVersionAuth")
public class PassportVersionAuthorizationService {
    private final PassportAuthorizationService authorization;

    public PassportVersionAuthorizationService(PassportAuthorizationService authorization) {
        this.authorization = authorization;
    }

    public boolean canRead(UUID organizationId, Authentication authentication) {
        return authorization.canRead(organizationId, authentication);
    }

    public boolean canCreate(UUID organizationId, Authentication authentication) {
        return authorization.canCreate(organizationId, authentication);
    }
}
