package com.acmeretail.sapmigration.repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Abstraction over the raw "data warehouse" rows consumed by the migrated SAP services.
 * Backed by JSON fixtures under {@code classpath:demo-data/} so a real database or
 * warehouse client can replace it without changing service logic.
 */
public interface DemoDataRepository {

    /**
     * Raw material/stock rows (replaces MARA/MAKT/MARC/MARD/MSEG/MKPF query).
     */
    List<Map<String, Object>> findAllInventoryRows();

    /**
     * All vendor master rows (replaces LFA1/LFB1/ADR6 query).
     */
    List<Map<String, Object>> findAllVendors();

    /**
     * Single vendor master row for the given vendor number and company code.
     */
    Optional<Map<String, Object>> findVendor(String vendorNumber, String companyCode);

    /**
     * Purchase order line items for the given vendor number and company code
     * (replaces EKKO/EKPO join).
     */
    List<Map<String, Object>> findPurchaseOrdersByVendor(String vendorNumber, String companyCode);

    /**
     * Sample inbound order messages for order-sync demos and tests.
     */
    List<Map<String, Object>> findSampleOrderMessages();

    /**
     * Sample raw ORDERS05 IDoc segments for IDoc-parsing demos and tests.
     */
    List<Map<String, Object>> findSampleIdocSegments();
}
