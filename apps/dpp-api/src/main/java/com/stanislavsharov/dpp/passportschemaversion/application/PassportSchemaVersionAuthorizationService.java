package com.stanislavsharov.dpp.passportschemaversion.application;

import com.stanislavsharov.dpp.passportschema.application.PassportSchemaAuthorizationService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service("passportSchemaVersionAuth")
public class PassportSchemaVersionAuthorizationService {
    private final PassportSchemaAuthorizationService authorization;

    public PassportSchemaVersionAuthorizationService(PassportSchemaAuthorizationService authorization) {
        this.authorization = authorization;
    }

    public boolean canRead(Authentication authentication) {
        return authorization.canRead(authentication);
    }

    public boolean canCreate(Authentication authentication) {
        return authorization.canCreate(authentication);
    }
}
