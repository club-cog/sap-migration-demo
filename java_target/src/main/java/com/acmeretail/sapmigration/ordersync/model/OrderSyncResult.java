package com.acmeretail.sapmigration.ordersync.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/**
 * Processing result for a single order — replaces the IDoc status record.
 *
 * @param messageId     inbound message ID
 * @param status        processing status
 * @param orderNumber   created sales order number (VBELN), null on failure
 * @param errorMessages validation or creation errors
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record OrderSyncResult(
        String messageId,
        OrderStatus status,
        String orderNumber,
        List<String> errorMessages) {

    public OrderSyncResult {
        errorMessages = errorMessages == null ? List.of() : List.copyOf(errorMessages);
    }

    public static OrderSyncResult created(String messageId, String orderNumber) {
        return new OrderSyncResult(messageId, OrderStatus.CREATED, orderNumber, List.of());
    }

    public static OrderSyncResult failed(String messageId, List<String> errorMessages) {
        return new OrderSyncResult(messageId, OrderStatus.FAILED, null, errorMessages);
    }
}
