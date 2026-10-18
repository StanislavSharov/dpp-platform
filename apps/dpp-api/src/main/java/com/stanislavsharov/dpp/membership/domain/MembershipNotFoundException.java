
package com.stanislavsharov.dpp.membership.domain;

import java.util.UUID;

public class MembershipNotFoundException extends RuntimeException {

    public MembershipNotFoundException(UUID membershipId) {
        super("Membership not found: " + membershipId);
    }

    public MembershipNotFoundException() {
        super("Membership not found");
    }
}
