package com.acmeretail.sapmigration.vendorlookup.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/**
 * Input parameters — maps to ABAP function module IMPORTING parameters.
 *
 * @param vendorNumber IV_LIFNR
 * @param companyCode  IV_BUKRS, default '1000'
 * @param maxPoItems   IV_MAX_POS, default 50, 1..500
 * @param dateFrom     IV_DATE_FROM, optional; the service defaults it to today minus 365 days
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record VendorLookupRequest(
        @NotNull String vendorNumber,
        String companyCode,
        @Min(1) @Max(500) Integer maxPoItems,
        LocalDate dateFrom) {

    public static final String DEFAULT_COMPANY_CODE = "1000";
    public static final int DEFAULT_MAX_PO_ITEMS = 50;

    public VendorLookupRequest {
        companyCode = companyCode == null ? DEFAULT_COMPANY_CODE : companyCode;
        maxPoItems = maxPoItems == null ? DEFAULT_MAX_PO_ITEMS : maxPoItems;
    }

    public static VendorLookupRequest of(String vendorNumber) {
        return new VendorLookupRequest(vendorNumber, null, null, null);
    }
}
