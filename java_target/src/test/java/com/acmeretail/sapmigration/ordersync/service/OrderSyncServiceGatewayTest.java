package com.acmeretail.sapmigration.ordersync.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.acmeretail.sapmigration.ordersync.model.InboundOrderMessage;
import com.acmeretail.sapmigration.ordersync.model.OrderHeader;
import com.acmeretail.sapmigration.ordersync.model.OrderStatus;
import com.acmeretail.sapmigration.ordersync.model.OrderSyncBatchResult;
import com.acmeretail.sapmigration.ordersync.model.OrderSyncResult;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/** Gateway seam, exact validation messages and parse edge cases beyond the Python suite. */
class OrderSyncServiceGatewayTest {

    @Test
    void gatewayFailureBecomesFailedResultNotException() {
        OrderSyncService service = new OrderSyncService(order -> {
            throw new IllegalStateException("Sold-to party CUST-001 is blocked");
        });

        OrderSyncResult result = service.processSingleOrder(OrderSyncServiceTest.validMessage());

        assertThat(result.status()).isEqualTo(OrderStatus.FAILED);
        assertThat(result.orderNumber()).isNull();
        assertThat(result.errorMessages()).containsExactly("Sold-to party CUST-001 is blocked");
    }

    @Test
    void batchKeepsProcessingAfterGatewayFailure() {
        int[] calls = {0};
        OrderSyncService service = new OrderSyncService(order -> {
            if (++calls[0] == 1) {
                throw new IllegalStateException("BAPI error");
            }
            return "0000004711";
        });
        InboundOrderMessage message = OrderSyncServiceTest.validMessage();

        OrderSyncBatchResult batch = service.processOrderBatch(List.of(message, message));

        assertThat(batch.successful()).isEqualTo(1);
        assertThat(batch.failed()).isEqualTo(1);
        assertThat(batch.results()).extracting(OrderSyncResult::orderNumber)
                .containsExactly(null, "0000004711");
    }

    @Test
    void validationMessagesMatchPythonTextExactly() {
        OrderSyncService service = new OrderSyncService(new SimulatedOrderCreationGateway());
        OrderHeader base = OrderSyncServiceTest.validOrder();
        OrderHeader order = new OrderHeader(null, "", "", "", "", null, null, null, null, null,
                null, null, null, null,
                List.of(base.items().get(0).withQuantity(new java.math.BigDecimal("-1.50"))
                        .withMaterialNumber(null)));

        assertThat(service.validateOrder(order)).containsExactly(
                "Missing sold-to party (AG partner)",
                "Missing sales organization",
                "Missing distribution channel",
                "Missing division",
                "Item 000010: quantity must be positive (got -1.50)",
                "Item 000010: material_number or customer_material required");
        assertThat(service.validateOrder(order.withItems(List.of())))
                .contains("No order items found");
    }

    @Test
    void parseHandlesPricingDateUnknownPartnerAndDefaults() {
        OrderSyncService service = new OrderSyncService(new SimulatedOrderCreationGateway());

        OrderHeader order = service.parseIdocToOrder(List.of(
                Map.of("segment_type", "E1EDK03", "IDDAT", "026", "DATUM", "2024-06-20"),
                Map.of("segment_type", "E1EDKA1", "PARVW", "ZZ", "PARTN", "IGNORED"),
                Map.of("segment_type", "E1EDKA1", "PARVW", "RE", "PARTN", "CUST-BILL"),
                Map.of("segment_type", "E1EDP19", "QUALF", "002", "IDTNR", "NO-ITEM-YET"),
                Map.of("segment_type", "E1EDP01")));

        assertThat(order.pricingDate()).hasToString("2024-06-20");
        assertThat(order.documentType()).isEqualTo("ZOR");
        assertThat(order.currency()).isEqualTo("USD");
        assertThat(order.soldToParty()).isEmpty();
        assertThat(order.partners()).singleElement()
                .satisfies(p -> assertThat(p.number()).isEqualTo("CUST-BILL"));
        assertThat(order.items()).singleElement().satisfies(item -> {
            assertThat(item.itemNumber()).isEqualTo("000010");
            assertThat(item.quantity()).isEqualByComparingTo("0");
            assertThat(item.unitOfMeasure()).isEqualTo("EA");
            assertThat(item.materialNumber()).isNull();
        });
    }

    @Test
    void parseRejectsMalformedDate() {
        OrderSyncService service = new OrderSyncService(new SimulatedOrderCreationGateway());

        assertThatThrownBy(() -> service.parseIdocToOrder(List.of(
                Map.of("segment_type", "E1EDK03", "IDDAT", "012", "DATUM", "07/01/2024"))))
                .isInstanceOf(IdocParseException.class)
                .hasMessageContaining("DATUM");
    }

    @RepeatedTest(20)
    void simulatedGatewayReturnsTenDigitOrderNumber() {
        String orderNumber = new SimulatedOrderCreationGateway()
                .createOrder(OrderSyncServiceTest.validOrder());

        assertThat(orderNumber).matches("\\d{10}");
    }
}
