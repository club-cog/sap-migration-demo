package com.acmeretail.sapmigration.ordersync.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/**
 * Batch result — replaces the IDoc status table (BDIDOCSTAT).
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record OrderSyncBatchResult(
        int totalProcessed,
        int successful,
        int failed,
        List<OrderSyncResult> results) {

    public OrderSyncBatchResult {
        results = results == null ? List.of() : List.copyOf(results);
    }
}
