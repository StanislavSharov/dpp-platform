package com.stanislavsharov.dpp.organization.domain;

import java.util.UUID;

public class OrganizationNotFoundException extends RuntimeException{

    public OrganizationNotFoundException (UUID id){
        super("Organization not found: " + id);
    }
    public OrganizationNotFoundException (){
        super("Organizations not found: ");
    }

}
