package com.stanislavsharov.dpp.organization;

public class OrganizationAlreadyExistsException extends RuntimeException{

    public OrganizationAlreadyExistsException(String slug) {
        super("Organization already exist: " + slug);
    }

}
