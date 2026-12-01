package com.acmeretail.sapmigration.inventoryreport.service;

import com.acmeretail.sapmigration.inventoryreport.model.InventoryFilters;
import com.acmeretail.sapmigration.inventoryreport.model.InventoryItem;
import com.acmeretail.sapmigration.inventoryreport.model.InventoryReportResponse;
import com.acmeretail.sapmigration.inventoryreport.model.InventoryReportSummary;
import com.acmeretail.sapmigration.inventoryreport.model.StockStatus;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Inventory Report Service — migrated from Z_INVENTORY_REPORT.
 *
 * <p>Original ABAP: custom ALV report reading from MARA/MAKT/MARC/MARD tables.
 * Python: python_target/inventory_report/service.py. Same business logic
 * (stock status calculation, filtering, sorting), returned as a JSON-ready record.
 *
 * <p>Migration notes:
 * <ul>
 *   <li>ABAP traffic-light logic → {@link StockStatus} enum with identical thresholds</li>
 *   <li>ALV grid display → {@link InventoryReportResponse}</li>
 *   <li>Selection screen → {@link InventoryFilters} (query parameters)</li>
 *   <li>Python {@code Decimal} → {@link BigDecimal} with Python's default context
 *       (28 significant digits, ROUND_HALF_EVEN)</li>
 *   <li>sy-datum / {@code date.today()} → injected {@link Clock}</li>
 * </ul>
 */
@Service
public class InventoryReportService {

    /** Python's default decimal context: prec=28, rounding=ROUND_HALF_EVEN. */
    static final MathContext DECIMAL_CONTEXT = new MathContext(28, RoundingMode.HALF_EVEN);

    private static final BigDecimal WARNING_FACTOR = new BigDecimal("1.5");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal DEFAULT_UNIT_COST = BigDecimal.TEN;
    private static final String DEFAULT_CURRENCY = "USD";

    // ABAP: add_sort( 'STOCK_STATUS' position = 1 sort_up ) / add_sort( 'WERKS' position = 2 sort_up )
    private static final Comparator<InventoryItem> ALV_SORT =
            Comparator.comparing(InventoryItem::stockStatus).thenComparing(InventoryItem::plant);

    private final Clock clock;

    public InventoryReportService(Clock clock) {
        this.clock = clock;
    }

    /** {@link #calculateStockStatus(BigDecimal, BigDecimal, LocalDate, int, LocalDate)} using today's date. */
    public StockStatus calculateStockStatus(
            BigDecimal availableStock,
            BigDecimal reorderPoint,
            LocalDate lastReceiptDate,
            int staleDays) {
        return calculateStockStatus(
                availableStock, reorderPoint, lastReceiptDate, staleDays, LocalDate.now(clock));
    }

    /**
     * Determine traffic-light stock status.
     *
     * <p>Replicates ABAP FORM calculate_stock_status logic exactly:
     * red if stock &lt;= 0 or stock &lt; reorder point; yellow if stock &lt; reorder point * 1.5;
     * green otherwise; green is downgraded to yellow if no receipt in {@code staleDays}.
     */
    public StockStatus calculateStockStatus(
            BigDecimal availableStock,
            BigDecimal reorderPoint,
            LocalDate lastReceiptDate,
            int staleDays,
            LocalDate today) {
        // ABAP: IF labst <= 0. stock_status = '1'.
        if (availableStock.signum() <= 0) {
            return StockStatus.CRITICAL;
        }
        // ABAP: ELSEIF labst < minbe. stock_status = '1'.
        if (reorderPoint.signum() > 0 && availableStock.compareTo(reorderPoint) < 0) {
            return StockStatus.CRITICAL;
        }
        // ABAP: ELSEIF labst < ( minbe * '1.5' ). stock_status = '2'.
        if (reorderPoint.signum() > 0
                && availableStock.compareTo(reorderPoint.multiply(WARNING_FACTOR, DECIMAL_CONTEXT)) < 0) {
            return StockStatus.WARNING;
        }

        // ABAP: ELSE. stock_status = '3'.
        StockStatus status = StockStatus.HEALTHY;

        // ABAP: IF lv_age > p_stale AND stock_status = '3'. stock_status = '2'. (stale stock downgrade)
        if (lastReceiptDate != null) {
            long age = ChronoUnit.DAYS.between(lastReceiptDate, today);
            if (age > staleDays && status == StockStatus.HEALTHY) {
                status = StockStatus.WARNING;
            }
        }

        return status;
    }

    /**
     * Stock level as percentage of reorder point.
     *
     * <p>Matches ABAP: IF minbe &gt; 0 THEN (labst / minbe) * 100 ELSE 100.
     */
    public BigDecimal calculateStockPercentage(BigDecimal availableStock, BigDecimal reorderPoint) {
        if (reorderPoint.signum() > 0) {
            return availableStock.divide(reorderPoint, DECIMAL_CONTEXT).multiply(HUNDRED, DECIMAL_CONTEXT);
        }
        return HUNDRED;
    }

    /** Apply status filter checkboxes — matches ABAP FORM filter_by_status. */
    public List<InventoryItem> filterByStatus(List<InventoryItem> items, InventoryFilters filters) {
        Set<StockStatus> allowedStatuses = EnumSet.noneOf(StockStatus.class);
        // ABAP: WHEN '1'. IF p_red = 'X'. APPEND ls_inv TO lt_filtered.
        if (filters.showCritical()) {
            allowedStatuses.add(StockStatus.CRITICAL);
        }
        // ABAP: WHEN '2'. IF p_yellow = 'X'. APPEND ls_inv TO lt_filtered.
        if (filters.showWarning()) {
            allowedStatuses.add(StockStatus.WARNING);
        }
        // ABAP: WHEN '3'. IF p_green = 'X'. APPEND ls_inv TO lt_filtered.
        if (filters.showHealthy()) {
            allowedStatuses.add(StockStatus.HEALTHY);
        }

        return items.stream().filter(item -> allowedStatuses.contains(item.stockStatus())).toList();
    }

    /**
     * Aggregate summary statistics — added value beyond the original ALV.
     *
     * <p>As in the Python service, {@code stale_materials} is not computed and stays 0.
     */
    public InventoryReportSummary buildSummary(List<InventoryItem> items) {
        int criticalCount = 0;
        int warningCount = 0;
        int healthyCount = 0;
        BigDecimal totalStockValue = BigDecimal.ZERO;
        int materialsBelowReorder = 0;

        for (InventoryItem item : items) {
            switch (item.stockStatus()) {
                case CRITICAL -> criticalCount++;
                case WARNING -> warningCount++;
                default -> healthyCount++;
            }

            totalStockValue = totalStockValue.add(item.stockValue(), DECIMAL_CONTEXT);

            if (item.reorderPoint().signum() > 0
                    && item.availableStock().compareTo(item.reorderPoint()) < 0) {
                materialsBelowReorder++;
            }
        }

        return new InventoryReportSummary(
                criticalCount, warningCount, healthyCount, totalStockValue, materialsBelowReorder, 0);
    }

    /**
     * Apply the selection-screen ranges to raw rows.
     *
     * <p>ABAP: SELECT ... WHERE c~werks IN s_werks AND d~lgort IN s_lgort
     * AND m~matkl IN s_matkl AND m~mtart IN s_mtart. An empty range selects everything.
     * In the Python service this happens in the warehouse query before
     * {@code generate_inventory_report}; here it runs on the demo-data rows.
     */
    public List<Map<String, Object>> selectRows(
            List<Map<String, Object>> rows, InventoryFilters filters) {
        return rows.stream()
                .filter(row -> inRange(filters.plants(), row.get("plant")))
                .filter(row -> inRange(filters.storageLocations(), row.get("storage_location")))
                .filter(row -> inRange(filters.materialGroups(), row.get("material_group")))
                .filter(row -> inRange(filters.materialTypes(), row.get("material_type")))
                .toList();
    }

    /**
     * Main orchestrator — replaces ABAP START-OF-SELECTION event block.
     *
     * @param rawData rows from the data warehouse query (replaces SAP SELECT); keys match the
     *                source table columns
     * @param filters selection parameters from the API request
     * @return complete report response with items, summary, and metadata
     */
    public InventoryReportResponse generateInventoryReport(
            List<Map<String, Object>> rawData, InventoryFilters filters) {
        // ABAP: lv_today = sy-datum.
        LocalDate today = LocalDate.now(clock);
        List<InventoryItem> items = new ArrayList<>();

        for (Map<String, Object> row : rawData) {
            BigDecimal available = toDecimal(row, "available_stock", BigDecimal.ZERO);
            BigDecimal inspection = toDecimal(row, "inspection_stock", BigDecimal.ZERO);
            BigDecimal blocked = toDecimal(row, "blocked_stock", BigDecimal.ZERO);
            BigDecimal reorder = toDecimal(row, "reorder_point", BigDecimal.ZERO);
            // ABAP: total_stock = labst + insme + speme.
            BigDecimal total = available.add(inspection, DECIMAL_CONTEXT).add(blocked, DECIMAL_CONTEXT);

            LocalDate lastReceipt = toDate(row.get("last_receipt_date"));

            StockStatus status = calculateStockStatus(
                    available, reorder, lastReceipt, filters.staleDays(), today);
            BigDecimal pct = calculateStockPercentage(available, reorder);

            // ABAP: stock_value = total_stock * 10. (placeholder unit cost; production would join MBEW)
            BigDecimal unitCost = toDecimal(row, "unit_cost", DEFAULT_UNIT_COST);
            BigDecimal stockValue = total.multiply(unitCost, DECIMAL_CONTEXT);

            items.add(new InventoryItem(
                    requiredString(row, "material_number"),
                    optionalString(row, "description", ""),
                    optionalString(row, "material_type", ""),
                    optionalString(row, "material_group", ""),
                    requiredString(row, "plant"),
                    optionalString(row, "storage_location", ""),
                    available,
                    inspection,
                    blocked,
                    total,
                    reorder,
                    toDecimal(row, "max_stock_level", BigDecimal.ZERO),
                    status,
                    pct,
                    lastReceipt,
                    // ABAP: currency = 'USD'.
                    optionalString(row, "currency", DEFAULT_CURRENCY),
                    stockValue));
        }

        // Filter by status checkboxes — ABAP: PERFORM filter_by_status.
        List<InventoryItem> filtered = new ArrayList<>(filterByStatus(items, filters));

        // Sort: status ascending (critical first), then plant — matches ALV sort config
        filtered.sort(ALV_SORT);

        InventoryReportSummary summary = buildSummary(filtered);

        return new InventoryReportResponse(
                OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS),
                filters,
                filtered.size(),
                summary,
                List.copyOf(filtered));
    }

    private static boolean inRange(List<String> range, Object value) {
        return range.isEmpty() || (value != null && range.contains(value.toString()));
    }

    /** Python: {@code Decimal(str(row.get(key, default)))}. */
    private static BigDecimal toDecimal(Map<String, Object> row, String key, BigDecimal defaultValue) {
        Object value = row.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        return new BigDecimal(value.toString());
    }

    private static LocalDate toDate(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDate date) {
            return date;
        }
        return LocalDate.parse(value.toString());
    }

    private static String requiredString(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Inventory row is missing required field: " + key);
        }
        return value.toString();
    }

    private static String optionalString(Map<String, Object> row, String key, String defaultValue) {
        Object value = row.get(key);
        return value == null ? defaultValue : value.toString();
    }
}
