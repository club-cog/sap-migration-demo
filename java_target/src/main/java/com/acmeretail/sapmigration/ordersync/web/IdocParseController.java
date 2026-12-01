package com.acmeretail.sapmigration.ordersync.web;

import com.acmeretail.sapmigration.ordersync.model.OrderHeader;
import com.acmeretail.sapmigration.ordersync.service.OrderSyncService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/idocs/parse} — parses raw ORDERS05 segment rows (EDIDD) into an
 * {@link OrderHeader}.
 */
@RestController
@RequestMapping("/api/idocs")
public class IdocParseController {

    private final OrderSyncService orderSyncService;

    public IdocParseController(OrderSyncService orderSyncService) {
        this.orderSyncService = orderSyncService;
    }

    @PostMapping("/parse")
    public OrderHeader parseIdocSegments(@RequestBody List<Map<String, Object>> segments) {
        return orderSyncService.parseIdocToOrder(segments);
    }
}
