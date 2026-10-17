package com.stanislavsharov.dpp.membership.domain;

import java.util.UUID;

public class MembershipNotFoundException extends  RuntimeException{
    public MembershipNotFoundException (UUID id){
        super("Organization not found: " + id);
    }
    public MembershipNotFoundException (){
        super("Organizations not found: ");
    }
}
