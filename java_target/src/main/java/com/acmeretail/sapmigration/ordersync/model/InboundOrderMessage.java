package com.acmeretail.sapmigration.ordersync.model;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Top-level inbound message — replaces the IDoc control (EDIDC) + data (EDIDD) structure.
 *
 * @param messageId    unique message ID (replaces IDoc DOCNUM)
 * @param messageType  message type (replaces MESTYP), default {@code ORDERS}
 * @param senderSystem sending system identifier
 * @param order        parsed order data
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record InboundOrderMessage(
        @NotNull String messageId,
        String messageType,
        String senderSystem,
        @NotNull @Valid OrderHeader order) {

    public static final String DEFAULT_MESSAGE_TYPE = "ORDERS";

    public InboundOrderMessage {
        if (messageType == null) {
            messageType = DEFAULT_MESSAGE_TYPE;
        }
    }

    public InboundOrderMessage(String messageId, OrderHeader order) {
        this(messageId, null, null, order);
    }

    public InboundOrderMessage withOrder(OrderHeader newOrder) {
        return new InboundOrderMessage(messageId, messageType, senderSystem, newOrder);
    }
}
