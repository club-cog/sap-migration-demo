package com.acmeretail.sapmigration.inventoryreport.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Single inventory line item — maps to ABAP ty_inventory structure.
 *
 * @param materialNumber   material number (MATNR)
 * @param description      material description (MAKTX)
 * @param materialType     material type (MTART)
 * @param materialGroup    material group (MATKL)
 * @param plant            plant code (WERKS)
 * @param storageLocation  storage location (LGORT)
 * @param availableStock   unrestricted stock (LABST)
 * @param inspectionStock  quality inspection stock (INSME)
 * @param blockedStock     blocked stock (SPEME)
 * @param totalStock       sum of all stock categories
 * @param reorderPoint     reorder point (MINBE)
 * @param maxStockLevel    maximum stock level (MABST)
 * @param stockStatus      traffic-light indicator
 * @param stockPercentage  stock level as % of reorder point
 * @param lastReceiptDate  last goods receipt date, or {@code null}
 * @param currency         currency code
 * @param stockValue       estimated stock value
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record InventoryItem(
        String materialNumber,
        String description,
        String materialType,
        String materialGroup,
        String plant,
        String storageLocation,
        BigDecimal availableStock,
        BigDecimal inspectionStock,
        BigDecimal blockedStock,
        BigDecimal totalStock,
        BigDecimal reorderPoint,
        BigDecimal maxStockLevel,
        StockStatus stockStatus,
        BigDecimal stockPercentage,
        LocalDate lastReceiptDate,
        String currency,
        BigDecimal stockValue) {
}
