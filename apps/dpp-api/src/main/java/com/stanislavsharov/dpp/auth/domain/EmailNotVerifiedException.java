package com.stanislavsharov.dpp.auth.domain;

public class EmailNotVerifiedException extends RuntimeException{

    public EmailNotVerifiedException () {super("Email address is not verified");}
}
