package com.acmeretail.sapmigration.vendorlookup.service;

/**
 * Replaces ABAP RAISE authorization_failed (Python: AuthorizationError).
 */
public class AuthorizationException extends RuntimeException {

    private final String companyCode;

    public AuthorizationException(String companyCode) {
        super("Authorization failed for company code " + companyCode);
        this.companyCode = companyCode;
    }

    public String getCompanyCode() {
        return companyCode;
    }
}
