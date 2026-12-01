package com.acmeretail.sapmigration.ordersync.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Order line item — maps to E1EDP01 + E1EDP19 segments / BAPISDITM.
 *
 * @param itemNumber       item number (POSEX)
 * @param materialNumber   SAP material number from E1EDP19 qualifier 002
 * @param customerMaterial customer material number from E1EDP19 qualifier 003
 * @param plant            delivering plant
 * @param quantity         order quantity (MENGE)
 * @param unitOfMeasure    unit of measure (MENEE), default {@code EA}
 * @param netPrice         net price (VPREI), default 0
 * @param itemCategory     item category (PSTYV)
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record OrderItem(
        @NotNull String itemNumber,
        String materialNumber,
        String customerMaterial,
        String plant,
        @NotNull BigDecimal quantity,
        String unitOfMeasure,
        BigDecimal netPrice,
        String itemCategory) {

    public static final String DEFAULT_UNIT_OF_MEASURE = "EA";

    public OrderItem {
        if (unitOfMeasure == null) {
            unitOfMeasure = DEFAULT_UNIT_OF_MEASURE;
        }
        if (netPrice == null) {
            netPrice = BigDecimal.ZERO;
        }
    }

    public OrderItem withQuantity(BigDecimal newQuantity) {
        return new OrderItem(itemNumber, materialNumber, customerMaterial, plant,
                newQuantity, unitOfMeasure, netPrice, itemCategory);
    }

    public OrderItem withMaterialNumber(String newMaterialNumber) {
        return new OrderItem(itemNumber, newMaterialNumber, customerMaterial, plant,
                quantity, unitOfMeasure, netPrice, itemCategory);
    }

    public OrderItem withCustomerMaterial(String newCustomerMaterial) {
        return new OrderItem(itemNumber, materialNumber, newCustomerMaterial, plant,
                quantity, unitOfMeasure, netPrice, itemCategory);
    }
}
