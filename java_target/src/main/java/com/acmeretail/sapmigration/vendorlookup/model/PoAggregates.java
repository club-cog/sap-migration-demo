package com.acmeretail.sapmigration.vendorlookup.model;

import java.math.BigDecimal;

/**
 * Result of the ABAP LOOP AT lt_po_hist aggregation (lv_total, lv_open).
 */
public record PoAggregates(BigDecimal totalValue, int openCount) {}
