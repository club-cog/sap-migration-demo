package com.acmeretail.sapmigration.ordersync.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.acmeretail.sapmigration.ordersync.service.OrderCreationGateway;
import com.acmeretail.sapmigration.ordersync.service.OrderSyncService;
import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderSyncController.class)
@Import(OrderSyncService.class)
class OrderSyncControllerTest {

    private static final String VALID_ORDER = """
            {
              "sales_org": "1000",
              "distribution_channel": "10",
              "division": "00",
              "sold_to_party": "CUST-001",
              "customer_po_date": "2024-06-15",
              "partners": [{"role": "AG", "number": "CUST-001"}],
              "items": [{"item_number": "000010", "material_number": "MAT-001",
                         "quantity": 100, "net_price": 25.50}]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderCreationGateway orderCreationGateway;

    @Test
    void syncsMixedBatchWithPerMessageResults() throws Exception {
        given(orderCreationGateway.createOrder(any())).willReturn("0000012345");

        String body = """
                [
                  {"message_id": "MSG-001", "sender_system": "EDI-GATEWAY", "order": %s},
                  {"message_id": "MSG-002", "order": {
                     "sales_org": "1000", "distribution_channel": "10", "division": "00",
                     "sold_to_party": "", "items": []}}
                ]
                """.formatted(VALID_ORDER);

        mockMvc.perform(post("/api/orders/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_processed").value(2))
                .andExpect(jsonPath("$.successful").value(1))
                .andExpect(jsonPath("$.failed").value(1))
                .andExpect(jsonPath("$.results[0].message_id").value("MSG-001"))
                .andExpect(jsonPath("$.results[0].status").value("created"))
                .andExpect(jsonPath("$.results[0].order_number").value("0000012345"))
                .andExpect(jsonPath("$.results[0].error_messages").isEmpty())
                .andExpect(jsonPath("$.results[1].message_id").value("MSG-002"))
                .andExpect(jsonPath("$.results[1].status").value("failed"))
                .andExpect(jsonPath("$.results[1].order_number").doesNotExist())
                .andExpect(jsonPath("$.results[1].error_messages[0]")
                        .value("Missing sold-to party (AG partner)"))
                .andExpect(jsonPath("$.results[1].error_messages[1]")
                        .value("No order items found"));

        verify(orderCreationGateway, times(1)).createOrder(any());
    }

    @Test
    void syncsDemoOrderMessagesFixture() throws Exception {
        given(orderCreationGateway.createOrder(any())).willReturn("0000000001");
        byte[] messages;
        try (InputStream in =
                new ClassPathResource("demo-data/order-sync-messages.json").getInputStream()) {
            messages = in.readAllBytes();
        }

        mockMvc.perform(post("/api/orders/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(messages))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_processed").value(2))
                .andExpect(jsonPath("$.successful").value(1))
                .andExpect(jsonPath("$.failed").value(1))
                .andExpect(jsonPath("$.results[0].status").value("created"))
                .andExpect(jsonPath("$.results[1].status").value("failed"));
    }

    @Test
    void gatewayFailureIsReportedAsFailedResult() throws Exception {
        given(orderCreationGateway.createOrder(any()))
                .willThrow(new IllegalStateException("Target system unavailable"));

        mockMvc.perform(post("/api/orders/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"message_id\": \"MSG-001\", \"order\": %s}]"
                                .formatted(VALID_ORDER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.failed").value(1))
                .andExpect(jsonPath("$.results[0].status").value("failed"))
                .andExpect(jsonPath("$.results[0].error_messages[0]")
                        .value("Target system unavailable"));
    }

    @Test
    void emptyBatchReturnsZeroTotals() throws Exception {
        mockMvc.perform(post("/api/orders/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_processed").value(0))
                .andExpect(jsonPath("$.results").isEmpty());
    }

    @Test
    void missingRequiredFieldReturns400() throws Exception {
        mockMvc.perform(post("/api/orders/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"order\": %s}]".formatted(VALID_ORDER)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.return_code").value(4))
                .andExpect(jsonPath("$.return_message").value("Request validation failed"))
                .andExpect(jsonPath("$.details[0]").value("[0].messageId: must not be null"));
    }

    @Test
    void unknownPartnerRoleReturns400() throws Exception {
        String order = VALID_ORDER.replace("\"role\": \"AG\"", "\"role\": \"XX\"");

        mockMvc.perform(post("/api/orders/sync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"message_id\": \"MSG-001\", \"order\": %s}]".formatted(order)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.return_code").value(4))
                .andExpect(jsonPath("$.return_message").value("Malformed request payload"));
    }
}
