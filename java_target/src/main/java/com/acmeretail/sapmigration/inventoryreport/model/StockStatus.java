package com.acmeretail.sapmigration.inventoryreport.model;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Traffic-light stock status indicator.
 *
 * <p>Maps to ABAP stock_status field:
 * '1' (red) -> CRITICAL, '2' (yellow) -> WARNING, '3' (green) -> HEALTHY.
 * Declaration order is the ALV sort order (critical first).
 */
public enum StockStatus {
    CRITICAL("critical"),
    WARNING("warning"),
    HEALTHY("healthy");

    private final String value;

    StockStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }
}
