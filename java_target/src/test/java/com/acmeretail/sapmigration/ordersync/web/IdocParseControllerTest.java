package com.acmeretail.sapmigration.ordersync.web;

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

@WebMvcTest(IdocParseController.class)
@Import(OrderSyncService.class)
class IdocParseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderCreationGateway orderCreationGateway;

    @Test
    void parsesDemoIdocSegmentsIntoOrderHeader() throws Exception {
        byte[] segments;
        try (InputStream in = new ClassPathResource("demo-data/idoc-segments.json").getInputStream()) {
            segments = in.readAllBytes();
        }

        mockMvc.perform(post("/api/idocs/parse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(segments))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.document_type").value("ZOR"))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.sales_org").value("1000"))
                .andExpect(jsonPath("$.distribution_channel").value("10"))
                .andExpect(jsonPath("$.division").value("00"))
                .andExpect(jsonPath("$.requested_delivery_date").value("2024-07-01"))
                .andExpect(jsonPath("$.customer_po_date").value("2024-06-15"))
                .andExpect(jsonPath("$.sold_to_party").value("CUST-001"))
                .andExpect(jsonPath("$.ship_to_party").value("CUST-002"))
                .andExpect(jsonPath("$.partners.length()").value(2))
                .andExpect(jsonPath("$.partners[0].role").value("AG"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].item_number").value("000010"))
                .andExpect(jsonPath("$.items[0].quantity").value(100))
                .andExpect(jsonPath("$.items[0].net_price").value(25.5))
                .andExpect(jsonPath("$.items[0].unit_of_measure").value("EA"))
                .andExpect(jsonPath("$.items[0].material_number").value("MAT-001"))
                .andExpect(jsonPath("$.items[0].customer_material").value("CUST-MAT-A"))
                .andExpect(jsonPath("$.items[1].item_number").value("000020"))
                .andExpect(jsonPath("$.items[1].material_number").value("MAT-002"));
    }

    @Test
    void malformedDateReturns400() throws Exception {
        mockMvc.perform(post("/api/idocs/parse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"segment_type": "E1EDK03", "IDDAT": "012", "DATUM": "not-a-date"}]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.return_code").value(4))
                .andExpect(jsonPath("$.return_message").value("Malformed IDoc segment payload"));
    }

    @Test
    void nonArrayBodyReturns400() throws Exception {
        mockMvc.perform(post("/api/idocs/parse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"segment_type\": \"E1EDK01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.return_code").value(4));
    }
}
