package com.acmeretail.sapmigration.vendorlookup.service;

import com.acmeretail.sapmigration.vendorlookup.model.PoAggregates;
import com.acmeretail.sapmigration.vendorlookup.model.PurchaseOrderItem;
import com.acmeretail.sapmigration.vendorlookup.model.VendorDetail;
import com.acmeretail.sapmigration.vendorlookup.model.VendorLookupRequest;
import com.acmeretail.sapmigration.vendorlookup.model.VendorLookupResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Vendor Lookup Service — migrated from Z_RFC_VENDOR_LOOKUP (Python: python_target/vendor_lookup/service.py).
 */
@Service
public class VendorLookupService {

    static final int DEFAULT_LOOKBACK_DAYS = 365;

    private final Clock clock;

    public VendorLookupService(Clock clock) {
        this.clock = clock;
    }

    /**
     * Total PO value and open PO count. Matches ABAP LOOP AT lt_po_hist:
     * {@code lv_total = lv_total + ( ls_po-netpr * ls_po-menge )} and
     * {@code IF ls_po-elikz = ' '. lv_open = lv_open + 1.}
     */
    public PoAggregates calculatePoAggregates(List<PurchaseOrderItem> poItems) {
        BigDecimal totalValue = BigDecimal.ZERO;
        int openCount = 0;
        for (PurchaseOrderItem item : poItems) {
            totalValue = totalValue.add(item.netPrice().multiply(item.quantity()));
            if (!item.deliveryCompleted()) {
                openCount++;
            }
        }
        return new PoAggregates(totalValue, openCount);
    }

    /**
     * Main lookup logic — replaces the ABAP function module body.
     *
     * @param vendorData vendor master row (LFA1/LFB1/ADR6), or {@code null} if not found
     * @param poData     purchase order rows (EKKO/EKPO)
     * @throws VendorNotFoundException if {@code vendorData} is null
     */
    public VendorLookupResponse lookupVendor(
            VendorLookupRequest request, Map<String, Object> vendorData, List<Map<String, Object>> poData) {
        // ABAP: IF sy-subrc <> 0. RAISE vendor_not_found.
        if (vendorData == null) {
            throw new VendorNotFoundException(request.vendorNumber());
        }

        VendorDetail vendor = toVendorDetail(vendorData);

        // ABAP: IF iv_date_from IS INITIAL. lv_date_from = sy-datum - 365.
        LocalDate dateFrom = request.dateFrom() != null
                ? request.dateFrom()
                : LocalDate.now(clock).minusDays(DEFAULT_LOOKBACK_DAYS);

        List<PurchaseOrderItem> poItems = new ArrayList<>();
        for (Map<String, Object> row : poData) {
            LocalDate poDate = toDate(row.get("po_date"));
            // ABAP: WHERE h~bedat >= lv_date_from
            if (poDate != null && poDate.isBefore(dateFrom)) {
                continue;
            }
            poItems.add(toPurchaseOrderItem(row, poDate));
        }

        // ABAP: ORDER BY h~bedat DESCENDING UP TO iv_max_pos ROWS (stable sort, then limit)
        poItems.sort(Comparator.comparing(PurchaseOrderItem::poDate).reversed());
        List<PurchaseOrderItem> limited =
                List.copyOf(poItems.subList(0, Math.min(poItems.size(), request.maxPoItems())));

        PoAggregates aggregates = calculatePoAggregates(limited);
        vendor = vendor.withAggregates(aggregates.totalValue(), aggregates.openCount());

        return new VendorLookupResponse(
                vendor,
                limited,
                0,
                "Vendor " + request.vendorNumber() + " retrieved successfully. "
                        + limited.size() + " PO items returned.");
    }

    private static VendorDetail toVendorDetail(Map<String, Object> row) {
        return new VendorDetail(
                (String) row.get("vendor_number"),
                stringOr(row, "name1", ""),
                (String) row.get("name2"),
                (String) row.get("street"),
                (String) row.get("city"),
                (String) row.get("region"),
                (String) row.get("postal_code"),
                (String) row.get("country"),
                (String) row.get("phone"),
                (String) row.get("fax"),
                (String) row.get("email"),
                (String) row.get("account_group"),
                (String) row.get("payment_terms"),
                (String) row.get("recon_account"),
                stringOr(row, "currency", "USD"),
                booleanOr(row, "is_blocked"),
                booleanOr(row, "is_deleted"),
                BigDecimal.ZERO,
                0);
    }

    private static PurchaseOrderItem toPurchaseOrderItem(Map<String, Object> row, LocalDate poDate) {
        return new PurchaseOrderItem(
                (String) row.get("po_number"),
                (String) row.get("po_item"),
                poDate,
                (String) row.get("material_number"),
                (String) row.get("short_text"),
                toDecimal(row.get("quantity")),
                stringOr(row, "unit_of_measure", "EA"),
                toDecimal(row.get("net_price")),
                stringOr(row, "currency", "USD"),
                booleanOr(row, "delivery_completed"),
                (String) row.get("purchase_requisition"));
    }

    private static LocalDate toDate(Object value) {
        if (value instanceof String s) {
            return LocalDate.parse(s);
        }
        return (LocalDate) value;
    }

    /** Same as Python {@code Decimal(str(value))}: decimal string form, not binary floating point. */
    private static BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal d) {
            return d;
        }
        return new BigDecimal(value.toString());
    }

    private static String stringOr(Map<String, Object> row, String key, String defaultValue) {
        Object value = row.get(key);
        return value == null ? defaultValue : (String) value;
    }

    private static boolean booleanOr(Map<String, Object> row, String key) {
        return Boolean.TRUE.equals(row.get(key));
    }
}
