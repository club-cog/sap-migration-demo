package com.acmeretail.sapmigration.vendorlookup.web;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.acmeretail.sapmigration.repository.DemoDataRepository;
import com.acmeretail.sapmigration.vendorlookup.service.CompanyCodeAuthorityCheck;
import com.acmeretail.sapmigration.vendorlookup.service.VendorLookupService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(VendorLookupController.class)
@Import({VendorLookupService.class, CompanyCodeAuthorityCheck.class, VendorLookupControllerTest.FixedClock.class})
class VendorLookupControllerTest {

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DemoDataRepository repository;

    @Test
    void lookupReturns200WithVendorAndPoHistory() throws Exception {
        given(repository.findVendor("0000001000", "1000")).willReturn(Optional.of(Map.of(
                "vendor_number", "0000001000", "company_code", "1000", "name1", "Acme Supplies Inc.")));
        given(repository.findPurchaseOrdersByVendor("0000001000", "1000")).willReturn(List.of(
                Map.of("po_number", "4500001100", "po_item", "00010", "po_date", "2026-09-02",
                        "quantity", 500, "unit_of_measure", "KG", "net_price", 8.75, "delivery_completed", true),
                Map.of("po_number", "4500001234", "po_item", "00010", "po_date", "2026-11-01",
                        "quantity", 100, "unit_of_measure", "EA", "net_price", 25.50, "delivery_completed", false),
                Map.of("po_number", "4500000001", "po_item", "00010", "po_date", "2025-11-30",
                        "quantity", 1, "unit_of_measure", "EA", "net_price", 1, "delivery_completed", false)));

        mockMvc.perform(post("/api/vendors/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vendor_number\":\"0000001000\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.return_code").value(0))
                .andExpect(jsonPath("$.return_message")
                        .value("Vendor 0000001000 retrieved successfully. 2 PO items returned."))
                .andExpect(jsonPath("$.vendor.vendor_number").value("0000001000"))
                .andExpect(jsonPath("$.vendor.currency").value("USD"))
                .andExpect(jsonPath("$.vendor.total_po_value").value(6925.0))
                .andExpect(jsonPath("$.vendor.open_po_count").value(1))
                .andExpect(jsonPath("$.po_history.length()").value(2))
                .andExpect(jsonPath("$.po_history[0].po_number").value("4500001234"))
                .andExpect(jsonPath("$.po_history[0].po_date").value("2026-11-01"))
                .andExpect(jsonPath("$.po_history[1].po_number").value("4500001100"));
    }

    @Test
    void unknownVendorReturns404() throws Exception {
        given(repository.findVendor(anyString(), anyString())).willReturn(Optional.empty());

        mockMvc.perform(post("/api/vendors/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vendor_number\":\"9999999999\",\"company_code\":\"1000\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.return_code").value(1))
                .andExpect(jsonPath("$.return_message").value("Vendor 9999999999 not found"));
    }

    @Test
    void unauthorizedCompanyCodeReturns403() throws Exception {
        mockMvc.perform(post("/api/vendors/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vendor_number\":\"0000001000\",\"company_code\":\"9999\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.return_code").value(2))
                .andExpect(jsonPath("$.return_message").value("Authorization failed for company code 9999"));

        verifyNoInteractions(repository);
    }

    @Test
    void maxPoItemsOutOfRangeReturns400() throws Exception {
        mockMvc.perform(post("/api/vendors/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vendor_number\":\"0000001000\",\"max_po_items\":501}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.return_code").value(4));
    }
}
