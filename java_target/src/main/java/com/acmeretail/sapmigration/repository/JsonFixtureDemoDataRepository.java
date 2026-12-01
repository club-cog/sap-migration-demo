package com.acmeretail.sapmigration.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

/**
 * {@link DemoDataRepository} backed by JSON fixture files under {@code classpath:demo-data/}.
 */
@Repository
public class JsonFixtureDemoDataRepository implements DemoDataRepository {

    private static final TypeReference<List<Map<String, Object>>> ROW_LIST_TYPE =
            new TypeReference<>() {};

    private static final String INVENTORY_ROWS_PATH = "demo-data/inventory-rows.json";
    private static final String VENDORS_PATH = "demo-data/vendors.json";
    private static final String PURCHASE_ORDERS_PATH = "demo-data/purchase-orders.json";
    private static final String ORDER_SYNC_MESSAGES_PATH = "demo-data/order-sync-messages.json";
    private static final String IDOC_SEGMENTS_PATH = "demo-data/idoc-segments.json";

    private final List<Map<String, Object>> inventoryRows;
    private final List<Map<String, Object>> vendors;
    private final List<Map<String, Object>> purchaseOrders;
    private final List<Map<String, Object>> sampleOrderMessages;
    private final List<Map<String, Object>> sampleIdocSegments;

    public JsonFixtureDemoDataRepository(ObjectMapper objectMapper) {
        this.inventoryRows = loadRows(objectMapper, INVENTORY_ROWS_PATH);
        this.vendors = loadRows(objectMapper, VENDORS_PATH);
        this.purchaseOrders = loadRows(objectMapper, PURCHASE_ORDERS_PATH);
        this.sampleOrderMessages = loadRows(objectMapper, ORDER_SYNC_MESSAGES_PATH);
        this.sampleIdocSegments = loadRows(objectMapper, IDOC_SEGMENTS_PATH);
    }

    @Override
    public List<Map<String, Object>> findAllInventoryRows() {
        return inventoryRows;
    }

    @Override
    public List<Map<String, Object>> findAllVendors() {
        return vendors;
    }

    @Override
    public Optional<Map<String, Object>> findVendor(String vendorNumber, String companyCode) {
        if (vendorNumber == null) {
            return Optional.empty();
        }
        return vendors.stream()
                .filter(row -> Objects.equals(vendorNumber, row.get("vendor_number")))
                .filter(row -> matchesCompanyCode(row, companyCode))
                .findFirst();
    }

    @Override
    public List<Map<String, Object>> findPurchaseOrdersByVendor(
            String vendorNumber, String companyCode) {
        if (vendorNumber == null) {
            return List.of();
        }
        return purchaseOrders.stream()
                .filter(row -> Objects.equals(vendorNumber, row.get("vendor_number")))
                .filter(row -> matchesCompanyCode(row, companyCode))
                .toList();
    }

    @Override
    public List<Map<String, Object>> findSampleOrderMessages() {
        return sampleOrderMessages;
    }

    @Override
    public List<Map<String, Object>> findSampleIdocSegments() {
        return sampleIdocSegments;
    }

    private static boolean matchesCompanyCode(Map<String, Object> row, String companyCode) {
        if (companyCode == null || companyCode.isBlank()) {
            return true;
        }
        return Objects.equals(companyCode, row.get("company_code"));
    }

    private static List<Map<String, Object>> loadRows(
            ObjectMapper objectMapper, String classpathLocation) {
        ClassPathResource resource = new ClassPathResource(classpathLocation);
        try (InputStream in = resource.getInputStream()) {
            List<Map<String, Object>> parsed = objectMapper.readValue(in, ROW_LIST_TYPE);
            return parsed.stream()
                    .map(row -> Collections.unmodifiableMap(new LinkedHashMap<>(row)))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(
                    "Failed to load demo data fixture: " + classpathLocation, e);
        }
    }
}
