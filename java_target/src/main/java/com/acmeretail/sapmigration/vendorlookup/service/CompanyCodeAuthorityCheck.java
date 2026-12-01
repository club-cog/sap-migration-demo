package com.acmeretail.sapmigration.vendorlookup.service;

import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Replaces ABAP {@code AUTHORITY-CHECK OBJECT 'F_LFA1_BUK' ID 'BUKRS' FIELD iv_bukrs ID 'ACTVT' FIELD '03'}.
 * Display access is granted for the configured company codes; in production this is backed by
 * JWT claims instead of a static list.
 */
@Component
public class CompanyCodeAuthorityCheck {

    private final Set<String> authorizedCompanyCodes;

    public CompanyCodeAuthorityCheck(
            @Value("${sap.authorization.company-codes:1000,2000}") Set<String> authorizedCompanyCodes) {
        this.authorizedCompanyCodes = Set.copyOf(authorizedCompanyCodes);
    }

    /**
     * @throws AuthorizationException if the company code is not authorized (ABAP sy-subrc &lt;&gt; 0)
     */
    public void checkDisplay(String companyCode) {
        if (companyCode == null || !authorizedCompanyCodes.contains(companyCode)) {
            throw new AuthorizationException(companyCode);
        }
    }
}
