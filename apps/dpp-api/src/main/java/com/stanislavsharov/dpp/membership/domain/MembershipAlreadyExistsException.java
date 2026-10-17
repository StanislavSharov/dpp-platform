package com.stanislavsharov.dpp.membership.domain;

import java.util.UUID;

public class MembershipAlreadyExistsException extends RuntimeException {

    public MembershipAlreadyExistsException (UUID userId, UUID organizationId){
        super("Membership alreaady exsist: " + organizationId );
    }
}
