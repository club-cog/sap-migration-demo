package com.acmeretail.sapmigration.ordersync.service;

import com.acmeretail.sapmigration.ordersync.model.OrderHeader;

/**
 * Creates a sales order in the target system.
 *
 * <p>Replaces: {@code CALL FUNCTION 'BAPI_SALESORDER_CREATEFROMDAT2' ... IMPORTING
 * salesdocument = lv_vbeln}. Implementations signal a failed creation (BAPI return type
 * E/A) by throwing a {@link RuntimeException}; the caller turns it into a FAILED result.
 */
public interface OrderCreationGateway {

    /**
     * Creates the order and returns the target system's sales document number (VBELN).
     */
    String createOrder(OrderHeader order);
}
