package com.acmeretail.sapmigration.vendorlookup.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Vendor master data — maps to ABAP ty_vendor_detail structure.
 * Combines data from LFA1 (general), LFB1 (company code), ADR6 (email).
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record VendorDetail(
        String vendorNumber, // LIFNR
        String name1, // NAME1
        String name2, // NAME2
        String street, // STRAS
        String city, // ORT01
        String region, // REGIO
        String postalCode, // PSTLZ
        String country, // LAND1
        String phone, // TELF1
        String fax, // TELFX
        String email, // ADR6-SMTP_ADDR
        String accountGroup, // KTOKK
        String paymentTerms, // ZTERM
        String reconAccount, // AKONT
        String currency, // WAERS
        boolean isBlocked, // SPERR
        boolean isDeleted, // LOEVM
        BigDecimal totalPoValue,
        int openPoCount) {

    public VendorDetail {
        Objects.requireNonNull(vendorNumber, "vendorNumber");
        Objects.requireNonNull(name1, "name1");
        currency = currency == null ? "USD" : currency;
        totalPoValue = totalPoValue == null ? BigDecimal.ZERO : totalPoValue;
    }

    /** Copy with the ABAP ls_vendor-total_po_value / open_po_count aggregates set. */
    public VendorDetail withAggregates(BigDecimal totalPoValue, int openPoCount) {
        return new VendorDetail(vendorNumber, name1, name2, street, city, region, postalCode,
                country, phone, fax, email, accountGroup, paymentTerms, reconAccount, currency,
                isBlocked, isDeleted, totalPoValue, openPoCount);
    }
}
