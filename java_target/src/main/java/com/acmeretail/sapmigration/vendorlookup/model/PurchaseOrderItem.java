package com.acmeretail.sapmigration.vendorlookup.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Purchase order line item — maps to ABAP ty_po_history structure (EKKO/EKPO).
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PurchaseOrderItem(
        String poNumber, // EBELN
        String poItem, // EBELP
        LocalDate poDate, // BEDAT
        String materialNumber, // MATNR
        String shortText, // TXZ01
        BigDecimal quantity, // MENGE
        String unitOfMeasure, // MEINS
        BigDecimal netPrice, // NETPR
        String currency, // WAERS
        boolean deliveryCompleted, // ELIKZ
        String purchaseRequisition) { // BANFN

    public PurchaseOrderItem {
        Objects.requireNonNull(poNumber, "poNumber");
        Objects.requireNonNull(poItem, "poItem");
        Objects.requireNonNull(poDate, "poDate");
        Objects.requireNonNull(quantity, "quantity");
        Objects.requireNonNull(unitOfMeasure, "unitOfMeasure");
        Objects.requireNonNull(netPrice, "netPrice");
        currency = currency == null ? "USD" : currency;
    }
}
