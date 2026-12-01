package com.acmeretail.sapmigration.ordersync.service;

import com.acmeretail.sapmigration.ordersync.model.InboundOrderMessage;
import com.acmeretail.sapmigration.ordersync.model.OrderHeader;
import com.acmeretail.sapmigration.ordersync.model.OrderItem;
import com.acmeretail.sapmigration.ordersync.model.OrderPartner;
import com.acmeretail.sapmigration.ordersync.model.OrderStatus;
import com.acmeretail.sapmigration.ordersync.model.OrderSyncBatchResult;
import com.acmeretail.sapmigration.ordersync.model.OrderSyncResult;
import com.acmeretail.sapmigration.ordersync.model.PartnerRole;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Order Sync service — migrated from Z_IDOC_ORDER_SYNC (inbound ORDERS05 IDoc processing).
 *
 * <ul>
 *   <li>IDoc segment parsing (E1EDK01, E1EDK03, E1EDKA1, E1EDP01, E1EDP19) → {@link #parseIdocToOrder}</li>
 *   <li>BAPI_SALESORDER_CREATEFROMDAT2 → {@link OrderCreationGateway}</li>
 *   <li>IDoc status records (51=error, 53=success) → {@link OrderSyncResult}</li>
 *   <li>LOOP AT idoc_contrl → {@link #processOrderBatch}</li>
 * </ul>
 *
 * <p>Python: {@code python_target/order_sync/service.py}.
 */
@Service
public class OrderSyncService {

    private static final Logger log = LoggerFactory.getLogger(OrderSyncService.class);

    private final OrderCreationGateway orderCreationGateway;

    public OrderSyncService(OrderCreationGateway orderCreationGateway) {
        this.orderCreationGateway = orderCreationGateway;
    }

    /**
     * Validates parsed order data before processing (ABAP checks before the BAPI call).
     *
     * @return error messages; empty when the order is valid
     */
    public List<String> validateOrder(OrderHeader order) {
        List<String> errors = new ArrayList<>();

        if (isBlank(order.soldToParty())) {
            errors.add("Missing sold-to party (AG partner)");
        }
        if (order.items().isEmpty()) {
            errors.add("No order items found");
        }
        if (isBlank(order.salesOrg())) {
            errors.add("Missing sales organization");
        }
        if (isBlank(order.distributionChannel())) {
            errors.add("Missing distribution channel");
        }
        if (isBlank(order.division())) {
            errors.add("Missing division");
        }

        for (OrderItem item : order.items()) {
            if (item.quantity() == null || item.quantity().signum() <= 0) {
                errors.add("Item " + item.itemNumber() + ": quantity must be positive (got "
                        + item.quantity() + ")");
            }
            if (isBlank(item.materialNumber()) && isBlank(item.customerMaterial())) {
                errors.add("Item " + item.itemNumber()
                        + ": material_number or customer_material required");
            }
        }

        return errors;
    }

    /**
     * Parses raw IDoc-like segment rows (EDIDD) into an {@link OrderHeader}.
     *
     * <p>Replaces ABAP {@code CASE lv_segment / WHEN 'E1EDK01' ...}:
     * <ul>
     *   <li>E1EDK01 → document_type, currency, sales area</li>
     *   <li>E1EDK03 → dates by IDDAT: 012=delivery, 022=PO date, 026=pricing</li>
     *   <li>E1EDKA1 → partners by PARVW: AG=sold-to, WE=ship-to, RE=bill-to, RG=payer</li>
     *   <li>E1EDP01 → item number, quantity, UOM, price, category, plant</li>
     *   <li>E1EDP19 → material ids by QUALF: 002=SAP material, 003=customer material</li>
     * </ul>
     *
     * @throws IdocParseException if a date or numeric field cannot be converted
     */
    public OrderHeader parseIdocToOrder(List<Map<String, Object>> rawSegments) {
        String documentType = OrderHeader.DEFAULT_DOCUMENT_TYPE;
        String currency = OrderHeader.DEFAULT_CURRENCY;
        String salesOrg = "";
        String distributionChannel = "";
        String division = "";
        String soldToParty = "";
        String shipToParty = null;
        LocalDate customerPoDate = null;
        LocalDate requestedDeliveryDate = null;
        LocalDate pricingDate = null;
        List<OrderPartner> partners = new ArrayList<>();
        List<ItemDraft> items = new ArrayList<>();
        ItemDraft currentItem = null;

        for (Map<String, Object> seg : rawSegments) {
            String segType = string(seg, "segment_type", "");

            switch (segType) {
                case "E1EDK01" -> {
                    documentType = string(seg, "BSART", OrderHeader.DEFAULT_DOCUMENT_TYPE);
                    currency = string(seg, "CURCY", OrderHeader.DEFAULT_CURRENCY);
                    salesOrg = string(seg, "SALES_ORG", "");
                    distributionChannel = string(seg, "DISTR_CHAN", "");
                    division = string(seg, "DIVISION", "");
                }
                case "E1EDK03" -> {
                    String qualifier = string(seg, "IDDAT", "");
                    LocalDate dateVal = date(seg, "DATUM");
                    switch (qualifier) {
                        case "012" -> requestedDeliveryDate = dateVal;
                        case "022" -> customerPoDate = dateVal;
                        case "026" -> pricingDate = dateVal;
                        default -> { }
                    }
                }
                case "E1EDKA1" -> {
                    String roleCode = string(seg, "PARVW", "");
                    String partnerNum = string(seg, "PARTN", "");
                    Optional<PartnerRole> role = PartnerRole.fromCodeIfKnown(roleCode);
                    if (role.isEmpty()) {
                        continue;
                    }
                    partners.add(new OrderPartner(role.get(), partnerNum));
                    if (role.get() == PartnerRole.SOLD_TO) {
                        soldToParty = partnerNum;
                    } else if (role.get() == PartnerRole.SHIP_TO) {
                        shipToParty = partnerNum;
                    }
                }
                case "E1EDP01" -> {
                    currentItem = new ItemDraft(
                            string(seg, "POSEX", "000010"),
                            decimal(seg, "MENGE"),
                            string(seg, "MENEE", OrderItem.DEFAULT_UNIT_OF_MEASURE),
                            decimal(seg, "VPREI"),
                            string(seg, "PSTYV", null),
                            string(seg, "PLANT", null));
                    items.add(currentItem);
                }
                case "E1EDP19" -> {
                    if (currentItem != null) {
                        String qualifier = string(seg, "QUALF", "");
                        String identifier = string(seg, "IDTNR", "");
                        if ("002".equals(qualifier)) {
                            currentItem.materialNumber = identifier;
                        } else if ("003".equals(qualifier)) {
                            currentItem.customerMaterial = identifier;
                        }
                    }
                }
                default -> { }
            }
        }

        return new OrderHeader(documentType, salesOrg, distributionChannel, division,
                soldToParty, shipToParty, null, customerPoDate, requestedDeliveryDate,
                pricingDate, currency, null, null, partners,
                items.stream().map(ItemDraft::toItem).toList());
    }

    /**
     * Processes a single inbound order message (body of ABAP LOOP AT idoc_contrl).
     * Never throws: validation and creation failures are returned as FAILED results.
     */
    public OrderSyncResult processSingleOrder(InboundOrderMessage message) {
        OrderHeader order = message.order();

        List<String> errors = validateOrder(order);
        if (!errors.isEmpty()) {
            log.warn("Order validation failed for message {}: {}", message.messageId(), errors);
            return OrderSyncResult.failed(message.messageId(), errors);
        }

        try {
            String orderNumber = orderCreationGateway.createOrder(order);
            log.info("Order {} created for message {} (sold-to: {}, {} items)",
                    orderNumber, message.messageId(), order.soldToParty(), order.items().size());
            // Replaces: BAPI_TRANSACTION_COMMIT EXPORTING wait = 'X'
            return OrderSyncResult.created(message.messageId(), orderNumber);
        } catch (RuntimeException exc) {
            // Replaces: BAPI_TRANSACTION_ROLLBACK
            log.error("Order creation failed for message {}: {}", message.messageId(),
                    exc.toString());
            String error = exc.getMessage() != null ? exc.getMessage() : exc.toString();
            return OrderSyncResult.failed(message.messageId(), List.of(error));
        }
    }

    /**
     * Processes a batch of inbound order messages (outer ABAP LOOP AT idoc_contrl).
     * Each message is processed independently, as IDoc-by-IDoc processing did.
     */
    public OrderSyncBatchResult processOrderBatch(List<InboundOrderMessage> messages) {
        List<OrderSyncResult> results = messages.stream().map(this::processSingleOrder).toList();

        int successful = (int) results.stream()
                .filter(r -> r.status() == OrderStatus.CREATED).count();
        int failed = (int) results.stream()
                .filter(r -> r.status() == OrderStatus.FAILED).count();

        return new OrderSyncBatchResult(results.size(), successful, failed, results);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isEmpty();
    }

    /** Python {@code seg.get(key, default)}: a present key wins even when its value is null. */
    private static String string(Map<String, Object> seg, String key, String defaultValue) {
        if (!seg.containsKey(key)) {
            return defaultValue;
        }
        Object value = seg.get(key);
        return value == null ? null : value.toString();
    }

    private static LocalDate date(Map<String, Object> seg, String key) {
        Object value = seg.get(key);
        if (!(value instanceof String text) || text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new IdocParseException("Invalid date in " + key + ": " + text, e);
        }
    }

    /** Python {@code Decimal(str(seg.get(key, 0)))}. */
    private static BigDecimal decimal(Map<String, Object> seg, String key) {
        Object value = seg.getOrDefault(key, 0);
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw new IdocParseException("Invalid number in " + key + ": " + value, e);
        }
    }

    /** Mutable item under construction: E1EDP19 rows fill in the preceding E1EDP01 item. */
    private static final class ItemDraft {
        private final String itemNumber;
        private final BigDecimal quantity;
        private final String unitOfMeasure;
        private final BigDecimal netPrice;
        private final String itemCategory;
        private final String plant;
        private String materialNumber;
        private String customerMaterial;

        private ItemDraft(String itemNumber, BigDecimal quantity, String unitOfMeasure,
                BigDecimal netPrice, String itemCategory, String plant) {
            this.itemNumber = itemNumber;
            this.quantity = quantity;
            this.unitOfMeasure = unitOfMeasure;
            this.netPrice = netPrice;
            this.itemCategory = itemCategory;
            this.plant = plant;
        }

        private OrderItem toItem() {
            return new OrderItem(itemNumber, materialNumber, customerMaterial, plant, quantity,
                    unitOfMeasure, netPrice, itemCategory);
        }
    }
}
