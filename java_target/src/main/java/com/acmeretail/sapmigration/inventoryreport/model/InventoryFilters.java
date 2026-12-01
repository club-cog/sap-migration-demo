package com.acmeretail.sapmigration.inventoryreport.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Min;
import java.util.List;

/**
 * Selection screen parameters — maps to ABAP selection screen block b01/b02.
 *
 * @param plants           plant codes (s_werks)
 * @param storageLocations storage location codes (s_lgort)
 * @param materialGroups   material group codes (s_matkl)
 * @param materialTypes    material type codes (s_mtart)
 * @param staleDays        days since last receipt to flag as stale (p_stale)
 * @param showCritical     include red status (p_red)
 * @param showWarning      include yellow status (p_yellow)
 * @param showHealthy      include green status (p_green)
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record InventoryFilters(
        List<String> plants,
        List<String> storageLocations,
        List<String> materialGroups,
        List<String> materialTypes,
        @Min(1) int staleDays,
        boolean showCritical,
        boolean showWarning,
        boolean showHealthy) {

    // ABAP: PARAMETERS p_stale TYPE i DEFAULT 90.
    public static final int DEFAULT_STALE_DAYS = 90;

    public InventoryFilters {
        plants = plants == null ? List.of() : List.copyOf(plants);
        storageLocations = storageLocations == null ? List.of() : List.copyOf(storageLocations);
        materialGroups = materialGroups == null ? List.of() : List.copyOf(materialGroups);
        materialTypes = materialTypes == null ? List.of() : List.copyOf(materialTypes);
    }

    /** Selection screen defaults: red and yellow checked, green unchecked. */
    public static InventoryFilters defaults() {
        return withStatusFlags(true, true, false);
    }

    public static InventoryFilters withStatusFlags(
            boolean showCritical, boolean showWarning, boolean showHealthy) {
        return new InventoryFilters(
                List.of(), List.of(), List.of(), List.of(),
                DEFAULT_STALE_DAYS, showCritical, showWarning, showHealthy);
    }
}
