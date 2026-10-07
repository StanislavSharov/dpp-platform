package com.stanislavsharov.dpp.organization.domain;

public class OrganizationAlreadyExistsException extends RuntimeException {
    public OrganizationAlreadyExistsException(String slug) {
        super("Organization with slug '" + slug + "' already exists");
    }
}
