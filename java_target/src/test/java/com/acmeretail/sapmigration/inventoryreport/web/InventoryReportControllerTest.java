package com.acmeretail.sapmigration.inventoryreport.web;

import static org.hamcrest.Matchers.contains;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.acmeretail.sapmigration.inventoryreport.service.InventoryReportService;
import com.acmeretail.sapmigration.repository.DemoDataRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(InventoryReportController.class)
@Import({InventoryReportService.class, InventoryReportControllerTest.FixedClockConfig.class})
class InventoryReportControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-01T08:00:00Z");
    private static final LocalDate TODAY = LocalDate.ofInstant(NOW, ZoneOffset.UTC);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DemoDataRepository repository;

    @BeforeEach
    void stubRows() {
        when(repository.findAllInventoryRows()).thenReturn(List.of(
                // healthy: 200 >= 1.5 * 100
                Map.ofEntries(
                        Map.entry("material_number", "MAT-001"),
                        Map.entry("description", "Widget A"),
                        Map.entry("material_type", "FERT"),
                        Map.entry("material_group", "001"),
                        Map.entry("plant", "2000"),
                        Map.entry("storage_location", "0001"),
                        Map.entry("available_stock", 200),
                        Map.entry("inspection_stock", 10),
                        Map.entry("blocked_stock", 5),
                        Map.entry("reorder_point", 100),
                        Map.entry("max_stock_level", 500),
                        Map.entry("last_receipt_date", TODAY.toString()),
                        Map.entry("currency", "USD"),
                        Map.entry("unit_cost", 25)),
                // critical: below reorder point
                Map.of(
                        "material_number", "MAT-002",
                        "plant", "1000",
                        "material_type", "FERT",
                        "available_stock", 30,
                        "reorder_point", 100,
                        "last_receipt_date", TODAY.toString(),
                        "unit_cost", 50),
                // critical: zero stock, default unit_cost 10, no receipt date
                Map.of(
                        "material_number", "MAT-003",
                        "plant", "2000",
                        "material_type", "FERT",
                        "available_stock", 0,
                        "reorder_point", 50),
                // warning: below 1.5 * reorder point
                Map.of(
                        "material_number", "MAT-004",
                        "plant", "1000",
                        "material_type", "HALB",
                        "available_stock", 120,
                        "reorder_point", 100,
                        "last_receipt_date", TODAY.minusDays(10).toString()),
                // healthy level but stale (120 days) -> warning when stale_days < 120
                Map.of(
                        "material_number", "MAT-005",
                        "plant", "1000",
                        "material_type", "HALB",
                        "available_stock", 300,
                        "reorder_point", 100,
                        "last_receipt_date", TODAY.minusDays(120).toString())));
    }

    @Test
    void defaultFiltersReturnCriticalAndWarningSortedByStatusThenPlant() throws Exception {
        mockMvc.perform(get("/api/inventory-report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generated_at").value("2026-12-01T08:00:00Z"))
                .andExpect(jsonPath("$.filters_applied.stale_days").value(90))
                .andExpect(jsonPath("$.filters_applied.show_healthy").value(false))
                .andExpect(jsonPath("$.filters_applied.plants").isEmpty())
                .andExpect(jsonPath("$.total_items").value(4))
                .andExpect(jsonPath("$.items[*].material_number")
                        .value(contains("MAT-002", "MAT-003", "MAT-004", "MAT-005")))
                .andExpect(jsonPath("$.items[*].stock_status")
                        .value(contains("critical", "critical", "warning", "warning")))
                .andExpect(jsonPath("$.items[0].stock_percentage").value(30.0))
                .andExpect(jsonPath("$.items[0].stock_value").value(1500))
                .andExpect(jsonPath("$.items[0].currency").value("USD"))
                .andExpect(jsonPath("$.items[1].stock_value").value(0))
                .andExpect(jsonPath("$.items[1].last_receipt_date").doesNotExist())
                .andExpect(jsonPath("$.items[2].stock_value").value(1200))
                .andExpect(jsonPath("$.summary.critical_count").value(2))
                .andExpect(jsonPath("$.summary.warning_count").value(2))
                .andExpect(jsonPath("$.summary.healthy_count").value(0))
                .andExpect(jsonPath("$.summary.total_stock_value").value(5700))
                .andExpect(jsonPath("$.summary.materials_below_reorder").value(2))
                .andExpect(jsonPath("$.summary.stale_materials").value(0));
    }

    @Test
    void appliesPlantSelectionAndHealthyCheckbox() throws Exception {
        mockMvc.perform(get("/api/inventory-report")
                        .param("plants", "2000")
                        .param("show_healthy", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filters_applied.plants").value(contains("2000")))
                .andExpect(jsonPath("$.total_items").value(2))
                .andExpect(jsonPath("$.items[*].material_number").value(contains("MAT-003", "MAT-001")))
                .andExpect(jsonPath("$.items[1].stock_status").value("healthy"))
                .andExpect(jsonPath("$.items[1].total_stock").value(215))
                .andExpect(jsonPath("$.items[1].stock_value").value(5375))
                .andExpect(jsonPath("$.items[1].last_receipt_date").value(TODAY.toString()));
    }

    @Test
    void staleDaysControlsStaleDowngrade() throws Exception {
        mockMvc.perform(get("/api/inventory-report")
                        .param("stale_days", "200")
                        .param("show_critical", "false")
                        .param("show_warning", "false")
                        .param("show_healthy", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].material_number").value(contains("MAT-005", "MAT-001")));
    }

    @Test
    void acceptsCommaSeparatedSelectionValues() throws Exception {
        mockMvc.perform(get("/api/inventory-report").param("material_types", "HALB,FERT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filters_applied.material_types").value(contains("HALB", "FERT")))
                .andExpect(jsonPath("$.total_items").value(4));
    }

    @Test
    void rejectsStaleDaysBelowOne() throws Exception {
        mockMvc.perform(get("/api/inventory-report").param("stale_days", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.return_code").value(4))
                .andExpect(jsonPath("$.return_message").value("Invalid filter parameters"))
                .andExpect(jsonPath("$.details[0]").value(org.hamcrest.Matchers.startsWith("stale_days")));
    }

    @Test
    void rejectsNonNumericStaleDays() throws Exception {
        mockMvc.perform(get("/api/inventory-report").param("stale_days", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.return_code").value(4));
    }
}
