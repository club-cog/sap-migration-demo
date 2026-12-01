package com.acmeretail.sapmigration.ordersync.web;

import com.acmeretail.sapmigration.ordersync.model.InboundOrderMessage;
import com.acmeretail.sapmigration.ordersync.model.OrderSyncBatchResult;
import com.acmeretail.sapmigration.ordersync.service.OrderSyncService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/orders/sync} — replaces inbound ORDERS05 IDoc delivery to Z_IDOC_ORDER_SYNC.
 * Always 200 for a well-formed batch; per-order failures are reported as FAILED results.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderSyncController {

    private final OrderSyncService orderSyncService;

    public OrderSyncController(OrderSyncService orderSyncService) {
        this.orderSyncService = orderSyncService;
    }

    @PostMapping("/sync")
    public OrderSyncBatchResult syncOrders(
            @RequestBody List<@Valid @NotNull InboundOrderMessage> messages) {
        return orderSyncService.processOrderBatch(messages);
    }
}
