package com.acmeretail.sapmigration.vendorlookup.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/**
 * Output — maps to ABAP function module EXPORTING parameters.
 *
 * @param returnCode EV_RETURN_CODE: 0=OK, 1=not found, 2=auth error
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record VendorLookupResponse(
        VendorDetail vendor,
        List<PurchaseOrderItem> poHistory,
        int returnCode,
        String returnMessage) {

    public VendorLookupResponse {
        poHistory = List.copyOf(poHistory);
    }
}
