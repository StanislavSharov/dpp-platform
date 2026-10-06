package com.stanislavsharov.dpp.organization;

import java.util.UUID;

public class OrganizationNotFoundException extends RuntimeException{

    public OrganizationNotFoundException (UUID id){
        super("Organization not found: " + id);
    }
    public OrganizationNotFoundException (){
        super("Organizations not found: ");
    }

}
