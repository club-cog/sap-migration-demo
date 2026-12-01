package com.acmeretail.sapmigration.vendorlookup.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.acmeretail.sapmigration.vendorlookup.model.PoAggregates;
import com.acmeretail.sapmigration.vendorlookup.model.PurchaseOrderItem;
import com.acmeretail.sapmigration.vendorlookup.model.VendorLookupRequest;
import com.acmeretail.sapmigration.vendorlookup.model.VendorLookupResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Port of tests/test_vendor_lookup.py — functional equivalence with ABAP Z_RFC_VENDOR_LOOKUP.
 */
class VendorLookupServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.now(CLOCK);

    private final VendorLookupService service = new VendorLookupService(CLOCK);

    private Map<String, Object> sampleVendorData;
    private List<Map<String, Object>> samplePoData;

    /** Fixture sample_vendor_data — joined LFA1 + LFB1 + ADR6 data. */
    @BeforeEach
    void sampleVendorData() {
        sampleVendorData = new HashMap<>();
        sampleVendorData.put("vendor_number", "0000001000");
        sampleVendorData.put("name1", "Acme Supplies Inc.");
        sampleVendorData.put("name2", "Eastern Division");
        sampleVendorData.put("street", "123 Industrial Pkwy");
        sampleVendorData.put("city", "Springfield");
        sampleVendorData.put("region", "IL");
        sampleVendorData.put("postal_code", "62701");
        sampleVendorData.put("country", "US");
        sampleVendorData.put("phone", "+1-217-555-0100");
        sampleVendorData.put("fax", "+1-217-555-0101");
        sampleVendorData.put("email", "orders@acme-supplies.example.com");
        sampleVendorData.put("account_group", "LIEF");
        sampleVendorData.put("payment_terms", "ZB30");
        sampleVendorData.put("recon_account", "160000");
        sampleVendorData.put("currency", "USD");
        sampleVendorData.put("is_blocked", false);
        sampleVendorData.put("is_deleted", false);
    }

    /** Fixture sample_po_data — EKKO + EKPO join. */
    @BeforeEach
    void samplePoData() {
        samplePoData = new ArrayList<>();
        samplePoData.add(poRow("4500001234", "00010", TODAY.minusDays(30), "MAT-001",
                "Widget A - Standard", 100, "EA", 25.50, false, "1000001234"));
        samplePoData.add(poRow("4500001234", "00020", TODAY.minusDays(30), "MAT-002",
                "Widget B - Premium", 50, "EA", 42.00, true, "1000001234"));
        samplePoData.add(poRow("4500001100", "00010", TODAY.minusDays(90), "MAT-003",
                "Gizmo C - Bulk", 500, "KG", 8.75, true, null));
    }

    /** calculate_po_aggregates — mirrors ABAP LOOP aggregation. */
    @Nested
    class CalculatePoAggregates {

        /** ABAP: lv_total = lv_total + ( ls_po-netpr * ls_po-menge ). */
        @Test
        void totalValueCalculation() {
            List<PurchaseOrderItem> items = List.of(
                    item("4500001234", "00010", "100", "25.50", false),
                    item("4500001234", "00020", "50", "42.00", true));

            PoAggregates aggregates = service.calculatePoAggregates(items);

            // 100 * 25.50 + 50 * 42.00 = 2550 + 2100 = 4650
            assertThat(aggregates.totalValue()).isEqualByComparingTo("4650.00");
        }

        /** ABAP: IF ls_po-elikz = ' '. lv_open = lv_open + 1. */
        @Test
        void openPoCount() {
            List<PurchaseOrderItem> items = List.of(
                    item("PO1", "10", "10", "5", false), // Open
                    item("PO2", "10", "20", "10", true)); // Closed

            assertThat(service.calculatePoAggregates(items).openCount()).isEqualTo(1);
        }

        @Test
        void emptyPoList() {
            PoAggregates aggregates = service.calculatePoAggregates(List.of());

            assertThat(aggregates.totalValue()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(aggregates.openCount()).isZero();
        }
    }

    /** lookup_vendor — end-to-end function module logic. */
    @Nested
    class LookupVendor {

        /** Matches ABAP: ev_return_code = 0, successful retrieval. */
        @Test
        void successfulLookup() {
            VendorLookupResponse response = service.lookupVendor(
                    VendorLookupRequest.of("0000001000"), sampleVendorData, samplePoData);

            assertThat(response.returnCode()).isZero();
            assertThat(response.vendor().vendorNumber()).isEqualTo("0000001000");
            assertThat(response.vendor().name1()).isEqualTo("Acme Supplies Inc.");
            assertThat(response.poHistory()).hasSize(3);
            assertThat(response.vendor().totalPoValue()).isPositive();
            assertThat(response.returnMessage()).contains("successfully");
        }

        /** ABAP: IF sy-subrc <> 0. RAISE vendor_not_found. */
        @Test
        void vendorNotFound() {
            VendorLookupRequest request = VendorLookupRequest.of("9999999999");

            assertThatThrownBy(() -> service.lookupVendor(request, null, List.of()))
                    .isInstanceOf(VendorNotFoundException.class)
                    .hasMessageContaining("9999999999");
        }

        /** ABAP: WHERE h~bedat >= lv_date_from. */
        @Test
        void poDateFiltering() {
            // Only include POs from the last 7 days (should exclude all sample POs)
            VendorLookupRequest request =
                    new VendorLookupRequest("0000001000", null, null, TODAY.minusDays(7));

            VendorLookupResponse response = service.lookupVendor(request, sampleVendorData, samplePoData);

            assertThat(response.returnCode()).isZero();
            assertThat(response.poHistory()).isEmpty();
        }

        /** ABAP: UP TO iv_max_pos ROWS. */
        @Test
        void poLimit() {
            VendorLookupRequest request = new VendorLookupRequest("0000001000", null, 2, null);

            VendorLookupResponse response = service.lookupVendor(request, sampleVendorData, samplePoData);

            assertThat(response.poHistory()).hasSizeLessThanOrEqualTo(2);
        }

        /** ABAP: ORDER BY h~bedat DESCENDING. */
        @Test
        void poSortedDescending() {
            VendorLookupResponse response = service.lookupVendor(
                    VendorLookupRequest.of("0000001000"), sampleVendorData, samplePoData);

            assertThat(response.poHistory())
                    .extracting(PurchaseOrderItem::poDate)
                    .isSortedAccordingTo(Comparator.reverseOrder());
        }

        /** Vendor with central block is returned (block is informational). */
        @Test
        void blockedVendorStillReturned() {
            sampleVendorData.put("is_blocked", true);

            VendorLookupResponse response = service.lookupVendor(
                    VendorLookupRequest.of("0000001000"), sampleVendorData, List.of());

            assertThat(response.vendor().isBlocked()).isTrue();
            assertThat(response.returnCode()).isZero();
        }
    }

    /** Java-only checks pinning the injected Clock and exact ABAP semantics (not in the Python suite). */
    @Nested
    class AbapParity {

        /** ABAP: lv_date_from = sy-datum - 365 when IV_DATE_FROM IS INITIAL. */
        @Test
        void defaultDateFromIsTodayMinus365Days() {
            List<Map<String, Object>> rows = List.of(
                    poRow("PO-EDGE", "00010", TODAY.minusDays(365), null, null, 1, "EA", 1, false, null),
                    poRow("PO-OLD", "00010", TODAY.minusDays(366), null, null, 1, "EA", 1, false, null));

            VendorLookupResponse response = service.lookupVendor(
                    VendorLookupRequest.of("0000001000"), sampleVendorData, rows);

            assertThat(response.poHistory()).extracting(PurchaseOrderItem::poNumber).containsExactly("PO-EDGE");
        }

        /** Sort descending first, then UP TO n ROWS keeps the newest items; aggregates cover returned rows only. */
        @Test
        void limitKeepsNewestAndAggregatesReturnedRowsAndMessage() {
            VendorLookupRequest request = new VendorLookupRequest("0000001000", null, 2, null);
            List<Map<String, Object>> rows = new ArrayList<>(samplePoData);
            java.util.Collections.reverse(rows);

            VendorLookupResponse response = service.lookupVendor(request, sampleVendorData, rows);

            assertThat(response.poHistory())
                    .extracting(PurchaseOrderItem::poDate)
                    .containsOnly(TODAY.minusDays(30));
            assertThat(response.vendor().totalPoValue()).isEqualByComparingTo("4650.00");
            assertThat(response.vendor().openPoCount()).isEqualTo(1);
            assertThat(response.returnMessage())
                    .isEqualTo("Vendor 0000001000 retrieved successfully. 2 PO items returned.");
        }
    }

    private static PurchaseOrderItem item(
            String poNumber, String poItem, String quantity, String netPrice, boolean deliveryCompleted) {
        return new PurchaseOrderItem(poNumber, poItem, TODAY, null, null, new BigDecimal(quantity), "EA",
                new BigDecimal(netPrice), null, deliveryCompleted, null);
    }

    private static Map<String, Object> poRow(
            String poNumber, String poItem, LocalDate poDate, String materialNumber, String shortText,
            Number quantity, String unitOfMeasure, Number netPrice, boolean deliveryCompleted,
            String purchaseRequisition) {
        Map<String, Object> row = new HashMap<>();
        row.put("po_number", poNumber);
        row.put("po_item", poItem);
        row.put("po_date", poDate.toString());
        row.put("material_number", materialNumber);
        row.put("short_text", shortText);
        row.put("quantity", quantity);
        row.put("unit_of_measure", unitOfMeasure);
        row.put("net_price", netPrice);
        row.put("currency", "USD");
        row.put("delivery_completed", deliveryCompleted);
        if (purchaseRequisition != null) {
            row.put("purchase_requisition", purchaseRequisition);
        }
        return row;
    }
}
