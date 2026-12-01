package com.acmeretail.sapmigration.inventoryreport.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.acmeretail.sapmigration.inventoryreport.model.InventoryFilters;
import com.acmeretail.sapmigration.inventoryreport.model.InventoryItem;
import com.acmeretail.sapmigration.inventoryreport.model.InventoryReportResponse;
import com.acmeretail.sapmigration.inventoryreport.model.StockStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Port of tests/test_inventory_report.py: functional equivalence between the ABAP
 * Z_INVENTORY_REPORT and the migrated implementation. Each test maps one-for-one to a Python
 * test (see {@link DisplayName}) with comments referencing the original ABAP code.
 */
class InventoryReportServiceTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-01T08:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.now(FIXED_CLOCK);

    private final InventoryReportService service = new InventoryReportService(FIXED_CLOCK);

    // -------------------------------------------------------------------------
    // calculateStockStatus — mirrors ABAP FORM calculate_stock_status
    // -------------------------------------------------------------------------

    /** Tests for traffic-light logic matching ABAP thresholds. */
    @Nested
    @DisplayName("TestCalculateStockStatus")
    class CalculateStockStatus {

        @Test
        @DisplayName("test_zero_stock_is_critical")
        void zeroStockIsCritical() {
            // ABAP: IF labst <= 0. stock_status = '1'.
            assertThat(service.calculateStockStatus(
                    new BigDecimal("0"), new BigDecimal("100"), TODAY, 90))
                    .isEqualTo(StockStatus.CRITICAL);
        }

        @Test
        @DisplayName("test_below_reorder_is_critical")
        void belowReorderIsCritical() {
            // ABAP: ELSEIF labst < minbe. stock_status = '1'.
            assertThat(service.calculateStockStatus(
                    new BigDecimal("80"), new BigDecimal("100"), TODAY, 90))
                    .isEqualTo(StockStatus.CRITICAL);
        }

        @Test
        @DisplayName("test_between_reorder_and_1_5x_is_warning")
        void betweenReorderAnd1_5xIsWarning() {
            // ABAP: ELSEIF labst < ( minbe * '1.5' ). stock_status = '2'.
            assertThat(service.calculateStockStatus(
                    new BigDecimal("120"), new BigDecimal("100"), TODAY, 90))
                    .isEqualTo(StockStatus.WARNING);
        }

        @Test
        @DisplayName("test_above_1_5x_reorder_is_healthy")
        void above1_5xReorderIsHealthy() {
            // ABAP: ELSE. stock_status = '3'.
            assertThat(service.calculateStockStatus(
                    new BigDecimal("200"), new BigDecimal("100"), TODAY, 90))
                    .isEqualTo(StockStatus.HEALTHY);
        }

        @Test
        @DisplayName("test_stale_stock_downgrades_healthy_to_warning")
        void staleStockDowngradesHealthyToWarning() {
            // ABAP: IF lv_age > p_stale AND stock_status = '3'. stock_status = '2'.
            LocalDate oldReceipt = TODAY.minusDays(120);
            assertThat(service.calculateStockStatus(
                    new BigDecimal("200"), new BigDecimal("100"), oldReceipt, 90))
                    .isEqualTo(StockStatus.WARNING);
        }

        @Test
        @DisplayName("test_stale_stock_does_not_downgrade_critical")
        void staleStockDoesNotDowngradeCritical() {
            // Stale override only applies to HEALTHY status.
            LocalDate oldReceipt = TODAY.minusDays(120);
            assertThat(service.calculateStockStatus(
                    new BigDecimal("50"), new BigDecimal("100"), oldReceipt, 90))
                    .isEqualTo(StockStatus.CRITICAL);
        }

        @Test
        @DisplayName("test_no_reorder_point_defaults_healthy")
        void noReorderPointDefaultsHealthy() {
            // ABAP: IF minbe > 0 ... ELSE stock_pct = 100 (implies healthy).
            assertThat(service.calculateStockStatus(
                    new BigDecimal("10"), new BigDecimal("0"), TODAY, 90))
                    .isEqualTo(StockStatus.HEALTHY);
        }

        @Test
        @DisplayName("test_no_receipt_date_stays_healthy")
        void noReceiptDateStaysHealthy() {
            // No last receipt date means stale check is skipped.
            assertThat(service.calculateStockStatus(
                    new BigDecimal("200"), new BigDecimal("100"), null, 90))
                    .isEqualTo(StockStatus.HEALTHY);
        }
    }

    // -------------------------------------------------------------------------
    // calculateStockPercentage — mirrors ABAP percentage calculation
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("TestCalculateStockPercentage")
    class CalculateStockPercentage {

        @Test
        @DisplayName("test_normal_percentage")
        void normalPercentage() {
            // ABAP: stock_pct = ( labst / minbe ) * 100.
            BigDecimal result = service.calculateStockPercentage(new BigDecimal("150"), new BigDecimal("100"));
            assertThat(result).isEqualByComparingTo(new BigDecimal("150"));
        }

        @Test
        @DisplayName("test_zero_reorder_returns_100")
        void zeroReorderReturns100() {
            // ABAP: IF minbe > 0 ... ELSE stock_pct = 100.
            BigDecimal result = service.calculateStockPercentage(new BigDecimal("50"), new BigDecimal("0"));
            assertThat(result).isEqualByComparingTo(new BigDecimal("100"));
        }

        @Test
        @DisplayName("test_below_reorder")
        void belowReorder() {
            BigDecimal result = service.calculateStockPercentage(new BigDecimal("30"), new BigDecimal("100"));
            assertThat(result).isEqualByComparingTo(new BigDecimal("30"));
        }
    }

    // -------------------------------------------------------------------------
    // filterByStatus — mirrors ABAP FORM filter_by_status
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("TestFilterByStatus")
    class FilterByStatus {

        private List<InventoryItem> sampleItems;

        @BeforeEach
        void sampleItems() {
            sampleItems = List.of(
                    makeItem(StockStatus.CRITICAL),
                    makeItem(StockStatus.WARNING),
                    makeItem(StockStatus.HEALTHY));
        }

        private InventoryItem makeItem(StockStatus status) {
            return new InventoryItem(
                    "MAT-001",
                    "Test Material",
                    "FERT",
                    "001",
                    "1000",
                    "0001",
                    new BigDecimal("100"),
                    new BigDecimal("0"),
                    new BigDecimal("0"),
                    new BigDecimal("100"),
                    new BigDecimal("50"),
                    new BigDecimal("0"),
                    status,
                    new BigDecimal("200"),
                    null,
                    "USD",
                    new BigDecimal("1000"));
        }

        @Test
        @DisplayName("test_show_only_critical")
        void showOnlyCritical() {
            // ABAP: WHEN '1'. IF p_red = 'X'. APPEND.
            InventoryFilters filters = InventoryFilters.withStatusFlags(true, false, false);
            List<InventoryItem> result = service.filterByStatus(sampleItems, filters);
            assertThat(result).hasSize(1);
            assertThat(result.get(0).stockStatus()).isEqualTo(StockStatus.CRITICAL);
        }

        @Test
        @DisplayName("test_show_critical_and_warning")
        void showCriticalAndWarning() {
            // Default filter settings from ABAP selection screen.
            InventoryFilters filters = InventoryFilters.withStatusFlags(true, true, false);
            List<InventoryItem> result = service.filterByStatus(sampleItems, filters);
            assertThat(result).hasSize(2);
        }

        @Test
        @DisplayName("test_show_all")
        void showAll() {
            InventoryFilters filters = InventoryFilters.withStatusFlags(true, true, true);
            List<InventoryItem> result = service.filterByStatus(sampleItems, filters);
            assertThat(result).hasSize(3);
        }
    }

    // -------------------------------------------------------------------------
    // generateInventoryReport — end-to-end integration test
    // -------------------------------------------------------------------------

    @Nested
    @DisplayName("TestGenerateInventoryReport")
    class GenerateInventoryReport {

        @Test
        @DisplayName("test_full_report_generation")
        void fullReportGeneration() {
            // End-to-end test matching the full ABAP START-OF-SELECTION flow.
            List<Map<String, Object>> rawData = List.of(
                    Map.ofEntries(
                            Map.entry("material_number", "MAT-001"),
                            Map.entry("description", "Widget A"),
                            Map.entry("material_type", "FERT"),
                            Map.entry("material_group", "001"),
                            Map.entry("plant", "1000"),
                            Map.entry("storage_location", "0001"),
                            Map.entry("available_stock", 200),
                            Map.entry("inspection_stock", 10),
                            Map.entry("blocked_stock", 5),
                            Map.entry("reorder_point", 100),
                            Map.entry("max_stock_level", 500),
                            Map.entry("last_receipt_date", TODAY.toString()),
                            Map.entry("unit_cost", 25)),
                    Map.ofEntries(
                            Map.entry("material_number", "MAT-002"),
                            Map.entry("description", "Widget B"),
                            Map.entry("material_type", "FERT"),
                            Map.entry("material_group", "001"),
                            Map.entry("plant", "1000"),
                            Map.entry("storage_location", "0001"),
                            Map.entry("available_stock", 30),
                            Map.entry("reorder_point", 100),
                            Map.entry("last_receipt_date", TODAY.toString()),
                            Map.entry("unit_cost", 50)),
                    Map.ofEntries(
                            Map.entry("material_number", "MAT-003"),
                            Map.entry("description", "Widget C"),
                            Map.entry("material_type", "FERT"),
                            Map.entry("material_group", "002"),
                            Map.entry("plant", "2000"),
                            Map.entry("storage_location", "0001"),
                            Map.entry("available_stock", 0),
                            Map.entry("reorder_point", 50),
                            Map.entry("unit_cost", 15)));

            InventoryFilters filters = InventoryFilters.withStatusFlags(true, true, true);

            InventoryReportResponse report = service.generateInventoryReport(rawData, filters);

            assertThat(report.totalItems()).isEqualTo(3);
            assertThat(report.summary().criticalCount()).isGreaterThanOrEqualTo(1);
            // Items sorted: critical first, then by plant
            assertThat(report.items().get(0).stockStatus()).isEqualTo(StockStatus.CRITICAL);
        }

        @Test
        @DisplayName("test_report_filters_correctly")
        void reportFiltersCorrectly() {
            // Verify status filter excludes healthy items by default.
            List<Map<String, Object>> rawData = List.of(
                    Map.of(
                            "material_number", "MAT-001",
                            "description", "Healthy Widget",
                            "plant", "1000",
                            "available_stock", 500,
                            "reorder_point", 100,
                            "last_receipt_date", TODAY.toString()));

            // Default filters: show critical + warning only
            InventoryFilters filters = InventoryFilters.defaults();
            InventoryReportResponse report = service.generateInventoryReport(rawData, filters);

            // Healthy item should be excluded
            assertThat(report.totalItems()).isEqualTo(0);
        }

        @Test
        @DisplayName("test_report_with_empty_data")
        void reportWithEmptyData() {
            // Matches ABAP: IF sy-subrc <> 0 → empty result.
            InventoryFilters filters = InventoryFilters.withStatusFlags(true, true, true);
            InventoryReportResponse report = service.generateInventoryReport(List.of(), filters);
            assertThat(report.totalItems()).isEqualTo(0);
            assertThat(report.items()).isEmpty();
        }
    }
}
