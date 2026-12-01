package com.acmeretail.sapmigration.inventoryreport.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Full report response — replaces ALV grid output.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record InventoryReportResponse(
        OffsetDateTime generatedAt,
        InventoryFilters filtersApplied,
        int totalItems,
        InventoryReportSummary summary,
        List<InventoryItem> items) {
}
