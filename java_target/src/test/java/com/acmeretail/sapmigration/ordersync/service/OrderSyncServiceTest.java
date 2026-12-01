package com.acmeretail.sapmigration.ordersync.service;

import static org.assertj.core.api.Assertions.assertThat;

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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * One-for-one port of tests/test_order_sync.py: functional equivalence between ABAP
 * Z_IDOC_ORDER_SYNC and the Java implementation. Uses the simulated BAPI gateway, as the
 * Python tests do.
 */
class OrderSyncServiceTest {

    private final OrderSyncService service =
            new OrderSyncService(new SimulatedOrderCreationGateway());

    /** A fully valid order matching a typical ORDERS05 IDoc. */
    static OrderHeader validOrder() {
        return new OrderHeader(
                "ZOR", "1000", "10", "00",
                "CUST-001", "CUST-001",
                "PO-2024-5678", LocalDate.of(2024, 6, 15), LocalDate.of(2024, 7, 1), null,
                "USD", null, null,
                List.of(
                        new OrderPartner(PartnerRole.SOLD_TO, "CUST-001"),
                        new OrderPartner(PartnerRole.SHIP_TO, "CUST-001")),
                List.of(
                        new OrderItem("000010", "MAT-001", null, "1000",
                                new BigDecimal("100"), "EA", new BigDecimal("25.50"), null),
                        new OrderItem("000020", "MAT-002", "CUST-MAT-002", "1000",
                                new BigDecimal("50"), "EA", new BigDecimal("42.00"), null)));
    }

    static InboundOrderMessage validMessage() {
        return new InboundOrderMessage("MSG-001", "ORDERS", "EDI-GATEWAY", validOrder());
    }

    /** Raw IDoc segment data — simulates the EDIDD table rows. */
    static List<Map<String, Object>> sampleIdocSegments() {
        return List.of(
                Map.of("segment_type", "E1EDK01", "BSART", "ZOR", "CURCY", "USD",
                        "SALES_ORG", "1000", "DISTR_CHAN", "10", "DIVISION", "00"),
                Map.of("segment_type", "E1EDK03", "IDDAT", "012", "DATUM", "2024-07-01"),
                Map.of("segment_type", "E1EDK03", "IDDAT", "022", "DATUM", "2024-06-15"),
                Map.of("segment_type", "E1EDKA1", "PARVW", "AG", "PARTN", "CUST-001"),
                Map.of("segment_type", "E1EDKA1", "PARVW", "WE", "PARTN", "CUST-002"),
                Map.of("segment_type", "E1EDP01", "POSEX", "000010", "MENGE", 100,
                        "MENEE", "EA", "VPREI", 25.50),
                Map.of("segment_type", "E1EDP19", "QUALF", "002", "IDTNR", "MAT-001"),
                Map.of("segment_type", "E1EDP19", "QUALF", "003", "IDTNR", "CUST-MAT-A"),
                Map.of("segment_type", "E1EDP01", "POSEX", "000020", "MENGE", 50,
                        "MENEE", "EA", "VPREI", 42.00),
                Map.of("segment_type", "E1EDP19", "QUALF", "002", "IDTNR", "MAT-002"));
    }

    private static OrderHeader withFirstItem(OrderHeader order, OrderItem firstItem) {
        List<OrderItem> items = new ArrayList<>(order.items());
        items.set(0, firstItem);
        return order.withItems(items);
    }

    /** validate_order — mirrors ABAP validation before BAPI call. */
    @Nested
    class TestValidateOrder {

        @Test
        void test_valid_order_passes() {
            List<String> errors = service.validateOrder(validOrder());
            assertThat(errors).isEmpty();
        }

        /** ABAP: IF ls_header-sold_to IS INITIAL → status '51'. */
        @Test
        void test_missing_sold_to() {
            List<String> errors = service.validateOrder(validOrder().withSoldToParty(""));
            assertThat(errors).anyMatch(e -> e.toLowerCase().contains("sold-to"));
        }

        /** ABAP: IF lt_items IS INITIAL → status '51'. */
        @Test
        void test_no_items() {
            List<String> errors = service.validateOrder(validOrder().withItems(List.of()));
            assertThat(errors).anyMatch(e -> e.toLowerCase().contains("no order items"));
        }

        /** Items with non-positive quantity are flagged. */
        @Test
        void test_zero_quantity_item() {
            OrderHeader order = validOrder();
            order = withFirstItem(order, order.items().get(0).withQuantity(new BigDecimal("0")));
            List<String> errors = service.validateOrder(order);
            assertThat(errors).anyMatch(e -> e.toLowerCase().contains("quantity"));
        }

        @Test
        void test_missing_material_and_customer_material() {
            OrderHeader order = validOrder();
            order = withFirstItem(order, order.items().get(0)
                    .withMaterialNumber(null).withCustomerMaterial(null));
            List<String> errors = service.validateOrder(order);
            assertThat(errors).anyMatch(e -> e.toLowerCase().contains("material"));
        }

        @Test
        void test_missing_sales_org() {
            List<String> errors = service.validateOrder(validOrder().withSalesOrg(""));
            assertThat(errors).anyMatch(e -> e.toLowerCase().contains("sales organization"));
        }
    }

    /** parse_idoc_to_order — mirrors ABAP segment parsing CASE/WHEN logic. */
    @Nested
    class TestParseIdocToOrder {

        /** ABAP: WHEN 'E1EDK01' → PERFORM parse_header_segment. */
        @Test
        void test_header_fields() {
            OrderHeader order = service.parseIdocToOrder(sampleIdocSegments());
            assertThat(order.documentType()).isEqualTo("ZOR");
            assertThat(order.currency()).isEqualTo("USD");
            assertThat(order.salesOrg()).isEqualTo("1000");
        }

        /** ABAP: WHEN 'E1EDK03' with IDDAT qualifiers 012, 022, 026. */
        @Test
        void test_date_parsing() {
            OrderHeader order = service.parseIdocToOrder(sampleIdocSegments());
            assertThat(order.requestedDeliveryDate()).isEqualTo(LocalDate.of(2024, 7, 1));
            assertThat(order.customerPoDate()).isEqualTo(LocalDate.of(2024, 6, 15));
        }

        /** ABAP: WHEN 'E1EDKA1' → sold-to (AG), ship-to (WE). */
        @Test
        void test_partner_parsing() {
            OrderHeader order = service.parseIdocToOrder(sampleIdocSegments());
            assertThat(order.soldToParty()).isEqualTo("CUST-001");
            assertThat(order.shipToParty()).isEqualTo("CUST-002");
            assertThat(order.partners()).hasSize(2);
        }

        /** ABAP: WHEN 'E1EDP01' → item number, qty, UOM, price. */
        @Test
        void test_item_parsing() {
            OrderHeader order = service.parseIdocToOrder(sampleIdocSegments());
            assertThat(order.items()).hasSize(2);
            assertThat(order.items().get(0).itemNumber()).isEqualTo("000010");
            assertThat(order.items().get(0).quantity()).isEqualByComparingTo("100");
            assertThat(order.items().get(1).itemNumber()).isEqualTo("000020");
        }

        /** ABAP: WHEN 'E1EDP19' → qualifier 002=SAP material, 003=customer material. */
        @Test
        void test_material_identification() {
            OrderHeader order = service.parseIdocToOrder(sampleIdocSegments());
            assertThat(order.items().get(0).materialNumber()).isEqualTo("MAT-001");
            assertThat(order.items().get(0).customerMaterial()).isEqualTo("CUST-MAT-A");
            assertThat(order.items().get(1).materialNumber()).isEqualTo("MAT-002");
        }
    }

    /** process_single_order — mirrors ABAP per-IDoc processing loop body. */
    @Nested
    class TestProcessSingleOrder {

        /** ABAP: BAPI returns no errors → BAPI_TRANSACTION_COMMIT → status '53'. */
        @Test
        void test_successful_order_creation() {
            OrderSyncResult result = service.processSingleOrder(validMessage());

            assertThat(result.status()).isEqualTo(OrderStatus.CREATED);
            assertThat(result.orderNumber()).isNotNull();
            assertThat(result.orderNumber()).hasSize(10); // SAP VBELN format
            assertThat(result.errorMessages()).isEmpty();
        }

        /** ABAP: Validation fails → set_idoc_status '51' 'E'. */
        @Test
        void test_validation_failure() {
            InboundOrderMessage message = validMessage();
            message = message.withOrder(message.order().withSoldToParty(""));
            OrderSyncResult result = service.processSingleOrder(message);

            assertThat(result.status()).isEqualTo(OrderStatus.FAILED);
            assertThat(result.errorMessages()).isNotEmpty();
        }
    }

    /** process_order_batch — mirrors ABAP LOOP AT idoc_contrl. */
    @Nested
    class TestProcessOrderBatch {

        /** Process batch with mix of valid and invalid orders. */
        @Test
        void test_mixed_batch() {
            List<InboundOrderMessage> messages = List.of(
                    new InboundOrderMessage("MSG-001", validOrder()),
                    new InboundOrderMessage("MSG-002", new OrderHeader(
                            null, "1000", "10", "00",
                            "", // Invalid: missing sold-to
                            null, null, null, null, null, null, null, null,
                            null,
                            List.of())), // Invalid: no items
                    new InboundOrderMessage("MSG-003", validOrder()));

            OrderSyncBatchResult batchResult = service.processOrderBatch(messages);

            assertThat(batchResult.totalProcessed()).isEqualTo(3);
            assertThat(batchResult.successful()).isEqualTo(2);
            assertThat(batchResult.failed()).isEqualTo(1);
            assertThat(batchResult.results().get(1).status()).isEqualTo(OrderStatus.FAILED);
        }

        @Test
        void test_empty_batch() {
            OrderSyncBatchResult batchResult = service.processOrderBatch(List.of());
            assertThat(batchResult.totalProcessed()).isZero();
            assertThat(batchResult.successful()).isZero();
            assertThat(batchResult.failed()).isZero();
        }
    }
}
