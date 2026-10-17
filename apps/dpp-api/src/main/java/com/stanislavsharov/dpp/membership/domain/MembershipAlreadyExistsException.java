package com.stanislavsharov.dpp.membership.domain;

import java.util.UUID;

public class MembershipAlreadyExistsException extends RuntimeException {

    public MembershipAlreadyExistsException (UUID userId, UUID organizationId){
        super("User " + userId
                + " is already a member of organization " + organizationId);
    }
}
