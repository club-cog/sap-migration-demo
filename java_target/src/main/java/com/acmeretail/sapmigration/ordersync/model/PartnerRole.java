package com.acmeretail.sapmigration.ordersync.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Optional;

/**
 * SAP partner function codes — maps to ABAP E1EDKA1-PARVW values.
 */
public enum PartnerRole {
    /** Sold-to party. */
    SOLD_TO("AG"),
    /** Ship-to party. */
    SHIP_TO("WE"),
    /** Bill-to party. */
    BILL_TO("RE"),
    /** Payer. */
    PAYER("RG");

    private final String code;

    PartnerRole(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }

    public static Optional<PartnerRole> fromCodeIfKnown(String code) {
        for (PartnerRole role : values()) {
            if (role.code.equals(code)) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }

    @JsonCreator
    public static PartnerRole fromCode(String code) {
        return fromCodeIfKnown(code)
                .orElseThrow(() -> new IllegalArgumentException("Unknown partner role: " + code));
    }
}
