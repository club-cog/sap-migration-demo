package com.acmeretail.sapmigration.ordersync.service;

import com.acmeretail.sapmigration.ordersync.model.OrderHeader;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Demo {@link OrderCreationGateway} that simulates BAPI_SALESORDER_CREATEFROMDAT2 by
 * generating a synthetic 10-digit order number (SAP VBELN format).
 *
 * <p>Python: {@code str(uuid.uuid4().int)[:10].zfill(10)}.
 */
@Component
public class SimulatedOrderCreationGateway implements OrderCreationGateway {

    static final int ORDER_NUMBER_LENGTH = 10;

    @Override
    public String createOrder(OrderHeader order) {
        UUID uuid = UUID.randomUUID();
        byte[] bytes = ByteBuffer.allocate(16)
                .putLong(uuid.getMostSignificantBits())
                .putLong(uuid.getLeastSignificantBits())
                .array();
        String digits = new BigInteger(1, bytes).toString();
        String prefix = digits.substring(0, Math.min(ORDER_NUMBER_LENGTH, digits.length()));
        return "0".repeat(ORDER_NUMBER_LENGTH - prefix.length()) + prefix;
    }
}
