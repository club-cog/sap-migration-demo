package com.acmeretail.sapmigration.inventoryreport.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.math.BigDecimal;

/**
 * Aggregated summary — additional value vs. the flat ALV grid.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record InventoryReportSummary(
        int criticalCount,
        int warningCount,
        int healthyCount,
        BigDecimal totalStockValue,
        int materialsBelowReorder,
        int staleMaterials) {
}
