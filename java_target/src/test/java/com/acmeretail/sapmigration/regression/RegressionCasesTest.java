package com.acmeretail.sapmigration.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.acmeretail.sapmigration.inventoryreport.model.InventoryFilters;
import com.acmeretail.sapmigration.inventoryreport.service.InventoryReportService;
import com.acmeretail.sapmigration.ordersync.model.InboundOrderMessage;
import com.acmeretail.sapmigration.ordersync.service.OrderSyncService;
import com.acmeretail.sapmigration.ordersync.service.SimulatedOrderCreationGateway;
import com.acmeretail.sapmigration.vendorlookup.model.VendorLookupRequest;
import com.acmeretail.sapmigration.vendorlookup.service.VendorLookupService;
import com.acmeretail.sapmigration.vendorlookup.service.VendorNotFoundException;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Regression cases for the three migrated objects (see {@code src/test/resources/regression/README.md}).
 *
 * <p>Runs every case in {@code regression/cases/*.json} against the Java services, normalises the
 * result and compares it with {@code regression/expected/<object>/<case_id>.json}. The expected
 * files were recorded from the Python reference implementation, with zero diffs to the Java
 * services, before it was removed. Run with {@code -Dregression.update=true} to rewrite them
 * after an intentional behaviour change.
 */
class RegressionCasesTest {

    private static final Path RESOURCES = Path.of("src/test/resources/regression");
    private static final Path CASES_DIR = RESOURCES.resolve("cases");
    private static final Path EXPECTED_DIR = RESOURCES.resolve("expected");
    private static final Path CONFIG = RESOURCES.resolve("config.json");
    private static final boolean UPDATE = Boolean.getBoolean("regression.update");

    private static final Pattern ORDER_NUMBER = Pattern.compile("^[0-9]{10}$");
    private static final String GENERATED_AT_PLACEHOLDER = "<generated_at>";
    private static final String ORDER_NUMBER_PLACEHOLDER = "<order_number:10 digits>";

    /** Reads case JSON like Spring's default ObjectMapper: floats as Double, integers as Integer/Long. */
    private static final ObjectMapper INPUT_MAPPER = new ObjectMapper();

    private static final ObjectMapper OUTPUT_MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .addModule(new SimpleModule().addSerializer(BigDecimal.class, new CanonicalDecimalSerializer()))
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(SerializationFeature.INDENT_OUTPUT)
            .build();

    private static final Clock CLOCK = pinnedClock();
    private static final InventoryReportService INVENTORY = new InventoryReportService(CLOCK);
    private static final VendorLookupService VENDOR = new VendorLookupService(CLOCK);
    private static final OrderSyncService ORDER_SYNC = new OrderSyncService(new SimulatedOrderCreationGateway());

    static Stream<Arguments> cases() throws IOException {
        List<Arguments> arguments = new ArrayList<>();
        try (Stream<Path> files = Files.list(CASES_DIR)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                Map<String, Object> suite = INPUT_MAPPER.readValue(file.toFile(), Map.class);
                for (Map<String, Object> testCase : maps(suite.get("cases"))) {
                    arguments.add(Arguments.of(suite.get("object"), testCase.get("id"), testCase.get("input")));
                }
            }
        }
        return arguments.stream();
    }

    @ParameterizedTest(name = "{0}/{1}")
    @MethodSource("cases")
    void runCase(String object, String caseId, Map<String, Object> input) throws IOException {
        Object result = switch (object) {
            case "inventory_report" -> runInventoryReport(input);
            case "vendor_lookup" -> runVendorLookup(input);
            case "order_sync" -> runOrderSync(input);
            default -> throw new IllegalArgumentException("Unknown regression object: " + object);
        };
        JsonNode actual = INPUT_MAPPER.readTree(
                OUTPUT_MAPPER.writeValueAsString(normalise(OUTPUT_MAPPER.valueToTree(result), null)));
        Path expectedFile = EXPECTED_DIR.resolve(object).resolve(caseId + ".json");
        if (UPDATE) {
            Files.createDirectories(expectedFile.getParent());
            OUTPUT_MAPPER.writeValue(expectedFile.toFile(), actual);
            return;
        }
        assertThat(expectedFile).as("expected output for %s/%s", object, caseId).exists();
        JsonNode expected = INPUT_MAPPER.readTree(expectedFile.toFile());
        if (!expected.equals(actual)) {
            assertThat(OUTPUT_MAPPER.writeValueAsString(actual))
                    .as("%s/%s differs from %s", object, caseId, expectedFile)
                    .isEqualTo(OUTPUT_MAPPER.writeValueAsString(expected));
            assertThat(actual).as("%s/%s (JSON types differ)", object, caseId).isEqualTo(expected);
        }
    }

    @Test
    void everyExpectedFileHasACase() throws IOException {
        Set<String> caseFiles = new TreeSet<>();
        cases().forEach(a -> caseFiles.add(a.get()[0] + "/" + a.get()[1] + ".json"));
        Set<String> expectedFiles = new TreeSet<>();
        try (Stream<Path> files = Files.walk(EXPECTED_DIR)) {
            files.filter(p -> p.toString().endsWith(".json"))
                    .forEach(p -> expectedFiles.add(EXPECTED_DIR.relativize(p).toString().replace('\\', '/')));
        }
        assertThat(caseFiles).as("cases").isNotEmpty();
        assertThat(expectedFiles).as("expected files without a case").isSubsetOf(caseFiles);
    }

    private static Object runInventoryReport(Map<String, Object> input) {
        return INVENTORY.generateInventoryReport(maps(input.get("rows")), filters(map(input.get("filters"))));
    }

    private static Object runVendorLookup(Map<String, Object> input) {
        Map<String, Object> request = map(input.get("request"));
        VendorLookupRequest lookupRequest = new VendorLookupRequest(
                (String) request.get("vendor_number"),
                (String) request.get("company_code"),
                (Integer) request.get("max_po_items"),
                request.get("date_from") == null ? null : LocalDate.parse((String) request.get("date_from")));
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            result.put("response", VENDOR.lookupVendor(
                    lookupRequest, map(input.get("vendor")), maps(input.get("purchase_orders"))));
        } catch (VendorNotFoundException e) {
            result.put("error", Map.of("type", "vendor_not_found", "message", e.getMessage()));
        }
        return result;
    }

    private static Object runOrderSync(Map<String, Object> input) {
        List<InboundOrderMessage> messages = maps(input.get("messages")).stream()
                .map(m -> new InboundOrderMessage(
                        (String) m.get("message_id"),
                        null,
                        (String) m.get("sender_system"),
                        ORDER_SYNC.parseIdocToOrder(maps(m.get("segments")))))
                .toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("messages", messages);
        result.put("batch", ORDER_SYNC.processOrderBatch(messages));
        return result;
    }

    /** Missing filter fields take the {@link InventoryFilters} defaults of the selection screen. */
    private static InventoryFilters filters(Map<String, Object> f) {
        return new InventoryFilters(
                strings(f.get("plants")),
                strings(f.get("storage_locations")),
                strings(f.get("material_groups")),
                strings(f.get("material_types")),
                ((Number) f.getOrDefault("stale_days", InventoryFilters.DEFAULT_STALE_DAYS)).intValue(),
                (Boolean) f.getOrDefault("show_critical", true),
                (Boolean) f.getOrDefault("show_warning", true),
                (Boolean) f.getOrDefault("show_healthy", false));
    }

    /**
     * Replaces values that are legitimately non-deterministic with placeholders, after checking
     * their format; a malformed value is left as-is so the diff reports it.
     */
    private static JsonNode normalise(JsonNode node, String key) {
        if (node instanceof ObjectNode object) {
            object.properties().forEach(e -> e.setValue(normalise(e.getValue(), e.getKey())));
        } else if (node instanceof ArrayNode array) {
            for (int i = 0; i < array.size(); i++) {
                array.set(i, normalise(array.get(i), null));
            }
        } else if ("generated_at".equals(key) && node.isTextual() && isOffsetDateTime(node.asText())) {
            return TextNode.valueOf(GENERATED_AT_PLACEHOLDER);
        } else if ("order_number".equals(key) && node.isTextual() && ORDER_NUMBER.matcher(node.asText()).matches()) {
            return TextNode.valueOf(ORDER_NUMBER_PLACEHOLDER);
        }
        return node;
    }

    private static boolean isOffsetDateTime(String text) {
        try {
            OffsetDateTime.parse(text);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    private static Clock pinnedClock() {
        try {
            Map<String, Object> config = INPUT_MAPPER.readValue(CONFIG.toFile(), Map.class);
            LocalDate today = LocalDate.parse((String) config.get("today"));
            return Clock.fixed(today.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read regression config " + CONFIG, e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> maps(Object value) {
        return value == null ? List.of() : (List<Map<String, Object>>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<String> strings(Object value) {
        return (List<String>) value;
    }

    /** Decimals compare by value: plain notation, no trailing zeros (scale-independent comparison). */
    private static final class CanonicalDecimalSerializer extends StdSerializer<BigDecimal> {
        private CanonicalDecimalSerializer() {
            super(BigDecimal.class);
        }

        @Override
        public void serialize(BigDecimal value, JsonGenerator gen, SerializerProvider provider) throws IOException {
            gen.writeString(value.signum() == 0 ? "0" : value.stripTrailingZeros().toPlainString());
        }
    }
}
